package com.netconfighub.configuration;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfigurationVersionRepository extends JpaRepository<ConfigurationVersion, Long> {
    List<ConfigurationVersion> findByConfigurationIdOrderByVersionNumberDesc(Long configurationId);
    Optional<ConfigurationVersion> findByConfigurationIdAndVersionNumber(Long configurationId, int versionNumber);
}
