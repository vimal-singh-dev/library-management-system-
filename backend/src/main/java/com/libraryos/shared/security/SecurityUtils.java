package com.libraryos.shared.security;

import com.libraryos.shared.exception.ForbiddenOperationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static Optional<UserPrincipal> getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public static UserPrincipal requirePrincipal() {
        return getCurrentPrincipal()
                .orElseThrow(() -> new ForbiddenOperationException("Authentication required"));
    }

    public static void assertInstitutionAccess(UUID resourceInstitutionId) {
        UserPrincipal principal = requirePrincipal();
        if (!principal.getInstitutionId().equals(resourceInstitutionId)) {
            throw new ForbiddenOperationException("Cross-institution access is prohibited");
        }
    }

    public static void assertBranchOrAdminAccess(UUID resourceBranchId) {
        UserPrincipal principal = requirePrincipal();
        if (principal.hasRole("SUPER_ADMIN") || principal.hasRole("LIBRARY_ADMIN")) {
            return;
        }
        if (principal.getBranchId() == null || !principal.getBranchId().equals(resourceBranchId)) {
            throw new ForbiddenOperationException("Cross-branch operational access is prohibited");
        }
    }
}
