package com.libraryos.shared.settings;

import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    private final ApplicationSettingRepository repository;
    private final AuditService auditService;

    public SettingsController(ApplicationSettingRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public record SettingUpsertRequest(@NotBlank String settingKey, @NotBlank String settingValue, String valueType, String description) {}

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public List<ApplicationSetting> listSettings() {
        var principal = SecurityUtils.requirePrincipal();
        return repository.findByInstitutionIdOrderBySettingKeyAsc(principal.getInstitutionId());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('SYSTEM_MANAGE')")
    public ApplicationSetting upsertSetting(@RequestBody SettingUpsertRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        ApplicationSetting setting = repository
                .findByInstitutionIdAndSettingKey(principal.getInstitutionId(), req.settingKey().trim())
                .orElseGet(() -> {
                    ApplicationSetting s = new ApplicationSetting();
                    s.setInstitutionId(principal.getInstitutionId());
                    s.setSettingKey(req.settingKey().trim());
                    return s;
                });
        setting.setSettingValue(req.settingValue());
        if (req.valueType() != null) setting.setValueType(req.valueType());
        if (req.description() != null) setting.setDescription(req.description());
        setting.setUpdatedBy(principal.getUserId());
        setting.setUpdatedAt(Instant.now());
        ApplicationSetting saved = repository.save(setting);
        auditService.log("SETTING_UPDATED", "APPLICATION_SETTING", saved.getSettingKey(),
                Map.of("key", saved.getSettingKey()));
        return saved;
    }
}
