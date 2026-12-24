package com.netconfighub.configuration;

import java.time.Instant;

public record ConfigurationResponse(
        Long id,
        Long deviceId,
        String configurationName,
        String description,
        String configurationContent,
        ConfigurationFormat configurationFormat,
        int currentVersion,
        String createdBy,
        Instant createdAt,
        Instant updatedAt) {

    static ConfigurationResponse from(Configuration configuration) {
        return new ConfigurationResponse(configuration.getId(), configuration.getDevice().getId(),
                configuration.getConfigurationName(), configuration.getDescription(),
                configuration.getConfigurationContent(), configuration.getConfigurationFormat(),
                configuration.getCurrentVersion(), configuration.getCreatedBy(),
                configuration.getCreatedAt(), configuration.getUpdatedAt());
    }
}
