package com.netconfighub.configuration;

import java.time.Instant;

public record ConfigurationVersionResponse(
        int versionNumber,
        String configurationContent,
        ConfigurationFormat configurationFormat,
        String changeDescription,
        String createdBy,
        Instant createdAt) {

    static ConfigurationVersionResponse from(ConfigurationVersion version) {
        return new ConfigurationVersionResponse(version.getVersionNumber(), version.getConfigurationContent(),
                version.getConfigurationFormat(), version.getChangeDescription(), version.getCreatedBy(),
                version.getCreatedAt());
    }
}
