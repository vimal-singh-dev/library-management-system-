package com.libraryos.iam.controller;

import com.libraryos.iam.domain.Branch;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/branches")
public class BranchController {

    private final BranchRepository branchRepository;
    private final InstitutionRepository institutionRepository;
    private final AuditService auditService;

    public BranchController(BranchRepository branchRepository, InstitutionRepository institutionRepository, AuditService auditService) {
        this.branchRepository = branchRepository;
        this.institutionRepository = institutionRepository;
        this.auditService = auditService;
    }

    public record BranchRequest(@NotBlank String code, @NotBlank String name, String address, String phone, String email, boolean isMain) {}

    @GetMapping("/public")
    public List<Branch> listPublicBranches() {
        return institutionRepository.findAll().stream()
                .findFirst()
                .map(inst -> branchRepository.findByInstitutionIdOrderByIsMainDescNameAsc(inst.getId()))
                .orElse(List.of());
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<Branch> listBranches() {
        var principal = SecurityUtils.requirePrincipal();
        return branchRepository.findByInstitutionIdOrderByIsMainDescNameAsc(principal.getInstitutionId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public Branch createBranch(@Valid @RequestBody BranchRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        branchRepository.findByInstitutionIdAndCode(principal.getInstitutionId(), req.code().trim().toUpperCase())
                .ifPresent(b -> { throw new ConflictException("BRANCH_CODE_EXISTS", "Branch code already exists."); });

        Branch branch = new Branch();
        branch.setInstitutionId(principal.getInstitutionId());
        branch.setCode(req.code().trim().toUpperCase());
        branch.setName(req.name().trim());
        branch.setAddress(req.address());
        branch.setPhone(req.phone());
        branch.setEmail(req.email());
        branch.setMain(req.isMain());
        Branch saved = branchRepository.save(branch);
        auditService.log("BRANCH_CREATED", "BRANCH", saved.getId().toString(), Map.of("code", saved.getCode()));
        return saved;
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public Branch updateBranch(@PathVariable UUID id, @Valid @RequestBody BranchRequest req) {
        Branch branch = branchRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        SecurityUtils.assertInstitutionAccess(branch.getInstitutionId());
        branch.setName(req.name().trim());
        branch.setAddress(req.address());
        branch.setPhone(req.phone());
        branch.setEmail(req.email());
        branch.setMain(req.isMain());
        branch.setUpdatedAt(Instant.now());
        Branch saved = branchRepository.save(branch);
        auditService.log("BRANCH_UPDATED", "BRANCH", saved.getId().toString(), Map.of("name", saved.getName()));
        return saved;
    }

    @GetMapping("/institution")
    @PreAuthorize("isAuthenticated()")
    public Institution getInstitution() {
        var principal = SecurityUtils.requirePrincipal();
        return institutionRepository.findById(principal.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Institution not found"));
    }
}
