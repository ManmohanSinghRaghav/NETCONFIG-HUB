package com.netconfighub.configuration;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfigurationRepository extends JpaRepository<Configuration, Long> {
    List<Configuration> findByDeviceIdOrderByCreatedAtDesc(Long deviceId);
    boolean existsByDeviceIdAndConfigurationNameIgnoreCase(Long deviceId, String name);
}
