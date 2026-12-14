package com.libraryos.iam.controller;

import com.libraryos.iam.domain.Role;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.domain.UserRole;
import com.libraryos.iam.dto.AuthDtos.UserProfileResponse;
import com.libraryos.iam.repository.RoleRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.iam.repository.UserRoleRepository;
import com.libraryos.iam.security.CustomUserDetailsService;
import com.libraryos.iam.security.PasswordPolicyValidator;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final CustomUserDetailsService userDetailsService;
    private final AuditService auditService;

    public UserController(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            CustomUserDetailsService userDetailsService,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.userDetailsService = userDetailsService;
        this.auditService = auditService;
    }

    public record ProvisionStaffRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank String fullName,
            String phone,
            UUID branchId,
            @NotBlank String roleCode
    ) {}

    public record UpdateUserStatusRequest(@NotBlank String status) {}
    public record AssignRoleRequest(@NotBlank String roleCode, UUID branchId) {}
    public record UpdateMyProfileRequest(@NotBlank String fullName, String phone) {}

    @GetMapping
    @PreAuthorize("hasAnyAuthority('USER_MANAGE', 'ADMIN_MANAGE')")
    public Page<UserProfileResponse> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var principal = SecurityUtils.requirePrincipal();
        return userRepository.findByInstitutionIdOrderByCreatedAtDesc(
                        principal.getInstitutionId(), PageRequest.of(page, Math.min(size, 100)))
                .map(u -> toDto(userDetailsService.buildPrincipal(u), u));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('USER_MANAGE', 'ADMIN_MANAGE')")
    @Transactional
    public UserProfileResponse provisionUser(@Valid @RequestBody ProvisionStaffRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        String targetRole = req.roleCode().trim().toUpperCase();
        if (("SUPER_ADMIN".equals(targetRole) || "LIBRARY_ADMIN".equals(targetRole)) && !actor.hasPermission("ADMIN_MANAGE")) {
            throw new ForbiddenOperationException("Only Super Admin can provision administrator accounts.");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_EXISTS", "Email already registered.");
        }
        passwordPolicyValidator.validate(req.password());
        Role role = roleRepository.findByCode(targetRole)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + targetRole));

        User user = new User();
        user.setInstitutionId(actor.getInstitutionId());
        user.setPrimaryBranchId(req.branchId() != null ? req.branchId() : actor.getBranchId());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setStatus("ACTIVE");
        user.setEmailVerified(true);
        User saved = userRepository.save(user);

        UserRole ur = new UserRole();
        ur.setUserId(saved.getId());
        ur.setRole(role);
        ur.setBranchId(user.getPrimaryBranchId());
        ur.setAssignedBy(actor.getUserId());
        userRoleRepository.save(ur);

        auditService.log("STAFF_PROVISIONED", "USER", saved.getId().toString(), Map.of("role", targetRole));
        return toDto(userDetailsService.buildPrincipal(saved), saved);
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAnyAuthority('USER_MANAGE', 'ADMIN_MANAGE')")
    @Transactional
    public UserProfileResponse updateStatus(@PathVariable UUID userId, @Valid @RequestBody UpdateUserStatusRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        User target = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        SecurityUtils.assertInstitutionAccess(target.getInstitutionId());

        String nextStatus = req.status().trim().toUpperCase();
        target.setStatus(nextStatus);
        if ("ACTIVE".equals(nextStatus)) {
            target.setLockedUntil(null);
            target.setFailedLoginAttempts(0);
        } else {
            target.setTokenVersion(target.getTokenVersion() + 1);
        }
        target.setUpdatedAt(Instant.now());
        User saved = userRepository.save(target);
        auditService.log("USER_STATUS_CHANGED", "USER", saved.getId().toString(),
                Map.of("status", nextStatus, "actor", actor.getEmail()));
        return toDto(userDetailsService.buildPrincipal(saved), saved);
    }

    @PutMapping("/{userId}/role")
    @PreAuthorize("hasAnyAuthority('ROLE_MANAGE', 'ADMIN_MANAGE')")
    @Transactional
    public UserProfileResponse assignRole(@PathVariable UUID userId, @Valid @RequestBody AssignRoleRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        User target = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        SecurityUtils.assertInstitutionAccess(target.getInstitutionId());

        Role role = roleRepository.findByCode(req.roleCode().trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
        userRoleRepository.deleteByUserId(userId);
        UserRole ur = new UserRole();
        ur.setUserId(userId);
        ur.setRole(role);
        ur.setBranchId(req.branchId() != null ? req.branchId() : target.getPrimaryBranchId());
        ur.setAssignedBy(actor.getUserId());
        userRoleRepository.save(ur);

        auditService.log("USER_ROLE_ASSIGNED", "USER", userId.toString(), Map.of("role", role.getCode()));
        return toDto(userDetailsService.buildPrincipal(target), target);
    }

    @PatchMapping("/me")
    @Transactional
    public UserProfileResponse updateMyProfile(@Valid @RequestBody UpdateMyProfileRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        User user = userRepository.findById(actor.getUserId()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        return toDto(userDetailsService.buildPrincipal(saved), saved);
    }

    private UserProfileResponse toDto(UserPrincipal principal, User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getInstitutionId(),
                user.getPrimaryBranchId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getStatus(),
                user.isEmailVerified(),
                user.isMfaEnabled(),
                principal.getRoles(),
                principal.getPermissions()
        );
    }
}
