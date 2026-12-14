package com.libraryos.iam.security;

import com.libraryos.shared.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final CookieAuthHelper cookieAuthHelper;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthenticationFilter(
            JwtTokenService jwtTokenService,
            CookieAuthHelper cookieAuthHelper,
            CustomUserDetailsService userDetailsService
    ) {
        this.jwtTokenService = jwtTokenService;
        this.cookieAuthHelper = cookieAuthHelper;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = resolveToken(request);
            if (token != null) {
                try {
                    Claims claims = jwtTokenService.parseAndValidate(token);
                    UUID userId = UUID.fromString(claims.getSubject());
                    int tokenVersion = claims.get("tv", Integer.class);
                    UserPrincipal principal = userDetailsService.loadByUserId(userId);
                    if (principal.isEnabled() && principal.getTokenVersion() == tokenVersion) {
                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                principal, null, principal.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                } catch (Exception ignored) {
                    // Invalid/expired token falls through as anonymous so Spring Security returns 401 on protected routes
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String cookieToken = cookieAuthHelper.readCookie(request, CookieAuthHelper.ACCESS_COOKIE).orElse(null);
        if (cookieToken != null) {
            return cookieToken;
        }
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }
}
