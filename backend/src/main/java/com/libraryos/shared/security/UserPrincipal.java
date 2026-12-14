package com.libraryos.shared.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class UserPrincipal implements UserDetails {

    private final UUID userId;
    private final UUID institutionId;
    private final UUID branchId;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final boolean active;
    private final int tokenVersion;
    private final Set<String> roles;
    private final Set<String> permissions;

    public UserPrincipal(
            UUID userId,
            UUID institutionId,
            UUID branchId,
            String email,
            String fullName,
            String passwordHash,
            boolean active,
            int tokenVersion,
            Set<String> roles,
            Set<String> permissions
    ) {
        this.userId = userId;
        this.institutionId = institutionId;
        this.branchId = branchId;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.active = active;
        this.tokenVersion = tokenVersion;
        this.roles = Set.copyOf(roles);
        this.permissions = Set.copyOf(permissions);
    }

    public UUID getUserId() { return userId; }
    public UUID getInstitutionId() { return institutionId; }
    public UUID getBranchId() { return branchId; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public int getTokenVersion() { return tokenVersion; }
    public Set<String> getRoles() { return roles; }
    public Set<String> getPermissions() { return permissions; }

    public boolean hasRole(String roleCode) {
        return roles.contains(roleCode);
    }

    public boolean hasPermission(String permissionCode) {
        return permissions.contains(permissionCode);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Stream.concat(
                roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)),
                permissions.stream().map(SimpleGrantedAuthority::new)
        ).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return active; }

    @Override
    public boolean isAccountNonLocked() { return active; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return active; }
}
