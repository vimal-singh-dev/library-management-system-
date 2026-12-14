package com.libraryos.seating.realtime;

import com.libraryos.iam.domain.Branch;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.iam.security.CookieAuthHelper;
import com.libraryos.iam.security.CustomUserDetailsService;
import com.libraryos.iam.security.JwtTokenService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final Pattern BRANCH_TOPIC = Pattern.compile("^/topic/branches/([0-9a-fA-F-]{36})/.*");

    private final LibraryOsProperties properties;
    private final JwtTokenService jwtTokenService;
    private final CustomUserDetailsService userDetailsService;
    private final BranchRepository branchRepository;

    public WebSocketConfig(
            LibraryOsProperties properties,
            JwtTokenService jwtTokenService,
            CustomUserDetailsService userDetailsService,
            BranchRepository branchRepository
    ) {
        this.properties = properties;
        this.jwtTokenService = jwtTokenService;
        this.userDetailsService = userDetailsService;
        this.branchRepository = branchRepository;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = properties.security().corsAllowedOrigins().toArray(String[]::new);
        registry.addEndpoint("/ws")
                .setAllowedOrigins(origins)
                .addInterceptors(new CookieTokenHandshakeInterceptor());
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new StompAuthChannelInterceptor());
    }

    private UserPrincipal authenticateToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Claims claims = jwtTokenService.parseAndValidate(token);
            UUID userId = UUID.fromString(claims.getSubject());
            int tv = claims.get("tv", Integer.class);
            UserPrincipal principal = userDetailsService.loadByUserId(userId);
            if (principal.isEnabled() && principal.getTokenVersion() == tv) {
                return principal;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private class CookieTokenHandshakeInterceptor implements HandshakeInterceptor {
        @Override
        public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler wsHandler, Map<String, Object> attributes) {
            if (request instanceof ServletServerHttpRequest servletReq) {
                HttpServletRequest req = servletReq.getServletRequest();
                if (req.getCookies() != null) {
                    for (Cookie cookie : req.getCookies()) {
                        if (CookieAuthHelper.ACCESS_COOKIE.equals(cookie.getName())) {
                            attributes.put("ACCESS_TOKEN", cookie.getValue());
                            break;
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Exception exception) {
        }
    }

    private class StompAuthChannelInterceptor implements ChannelInterceptor {
        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (accessor == null) {
                return message;
            }

            if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                String token = null;
                String authHeader = accessor.getFirstNativeHeader("Authorization");
                if (authHeader != null && authHeader.startsWith("Bearer ")) {
                    token = authHeader.substring(7).trim();
                } else if (accessor.getSessionAttributes() != null) {
                    Object cookieVal = accessor.getSessionAttributes().get("ACCESS_TOKEN");
                    if (cookieVal instanceof String s) {
                        token = s;
                    }
                }
                UserPrincipal principal = authenticateToken(token);
                if (principal == null) {
                    throw new AccessDeniedException("WebSocket authentication failed");
                }
                accessor.setUser(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                if (!(accessor.getUser() instanceof UsernamePasswordAuthenticationToken tokenAuth)
                        || !(tokenAuth.getPrincipal() instanceof UserPrincipal principal)) {
                    throw new AccessDeniedException("Unauthenticated WebSocket subscription");
                }
                String dest = accessor.getDestination();
                if (dest == null) {
                    throw new AccessDeniedException("Destination required");
                }
                Matcher matcher = BRANCH_TOPIC.matcher(dest);
                if (!matcher.matches()) {
                    throw new AccessDeniedException("Unauthorized topic subscription");
                }
                UUID branchId = UUID.fromString(matcher.group(1));
                Branch branch = branchRepository.findById(branchId)
                        .orElseThrow(() -> new AccessDeniedException("Branch not found"));
                if (!branch.getInstitutionId().equals(principal.getInstitutionId())) {
                    throw new AccessDeniedException("Cross-institution subscription denied");
                }
                if (!principal.hasRole("SUPER_ADMIN") && !principal.hasRole("LIBRARY_ADMIN")) {
                    if (principal.getBranchId() == null || !principal.getBranchId().equals(branchId)) {
                        throw new AccessDeniedException("Cross-branch subscription denied");
                    }
                }
            }
            return message;
        }
    }
}
