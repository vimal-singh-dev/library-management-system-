package com.libraryos.shared.settings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationSettingRepository extends JpaRepository<ApplicationSetting, UUID> {
    List<ApplicationSetting> findByInstitutionIdOrderBySettingKeyAsc(UUID institutionId);
    Optional<ApplicationSetting> findByInstitutionIdAndSettingKey(UUID institutionId, String settingKey);
}
