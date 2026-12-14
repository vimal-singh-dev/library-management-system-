package com.libraryos.iam.security;

import com.libraryos.iam.domain.User;
import com.libraryos.iam.domain.UserRole;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.iam.repository.UserRoleRepository;
import com.libraryos.shared.security.UserPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    public CustomUserDetailsService(UserRepository userRepository, UserRoleRepository userRoleRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return buildPrincipal(user);
    }

    @Transactional(readOnly = true)
    public UserPrincipal loadByUserId(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return buildPrincipal(user);
    }

    public UserPrincipal buildPrincipal(User user) {
        List<UserRole> assignments = userRoleRepository.findByUserId(user.getId());
        Set<String> roles = new HashSet<>();
        Set<String> permissions = new HashSet<>();
        for (UserRole ur : assignments) {
            roles.add(ur.getRole().getCode());
            ur.getRole().getPermissions().forEach(p -> permissions.add(p.getCode()));
        }
        boolean notLocked = user.getLockedUntil() == null || user.getLockedUntil().isBefore(Instant.now());
        boolean active = "ACTIVE".equals(user.getStatus()) && notLocked;
        return new UserPrincipal(
                user.getId(),
                user.getInstitutionId(),
                user.getPrimaryBranchId(),
                user.getEmail(),
                user.getFullName(),
                user.getPasswordHash(),
                active,
                user.getTokenVersion(),
                roles,
                permissions
        );
    }
}
