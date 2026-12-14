package com.libraryos.iam.controller;

import com.libraryos.iam.domain.Permission;
import com.libraryos.iam.domain.Role;
import com.libraryos.iam.repository.PermissionRepository;
import com.libraryos.iam.repository.RoleRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class RoleController {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final AuditService auditService;

    public RoleController(RoleRepository roleRepository, PermissionRepository permissionRepository, AuditService auditService) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.auditService = auditService;
    }

    public record UpdateRolePermissionsRequest(@NotEmpty Set<String> permissionCodes) {}

    @GetMapping("/roles")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public List<Role> listRoles() {
        return roleRepository.findAll();
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public List<Permission> listPermissions() {
        return permissionRepository.findAll();
    }

    @PutMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public Role updatePermissions(@PathVariable UUID roleId, @Valid @RequestBody UpdateRolePermissionsRequest req) {
        Role role = roleRepository.findById(roleId).orElseThrow(() -> new ResourceNotFoundException("Role not found"));
        Set<Permission> next = new HashSet<>();
        for (String code : req.permissionCodes()) {
            Permission perm = permissionRepository.findByCode(code)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission not found: " + code));
            next.add(perm);
        }
        role.setPermissions(next);
        Role saved = roleRepository.save(role);
        auditService.log("ROLE_PERMISSIONS_UPDATED", "ROLE", role.getCode(), Map.of("count", next.size()));
        return saved;
    }
}
