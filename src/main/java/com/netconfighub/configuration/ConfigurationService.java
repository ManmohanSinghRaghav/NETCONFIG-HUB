package com.netconfighub.configuration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.netconfighub.common.InvalidConfigurationException;
import com.netconfighub.common.ResourceNotFoundException;
import com.netconfighub.common.AuthenticatedUser;
import com.netconfighub.audit.AuditLogService;
import com.netconfighub.device.Device;
import com.netconfighub.device.DeviceRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ConfigurationService {
    private final ConfigurationRepository configurations;
    private final ConfigurationVersionRepository versions;
    private final DeviceRepository devices;
    private final AuditLogService auditLogs;
    private final ObjectMapper jsonMapper;
    private final YAMLMapper yamlMapper = new YAMLMapper();

    public ConfigurationService(ConfigurationRepository configurations,
                                ConfigurationVersionRepository versions,
                                DeviceRepository devices,
                                ObjectMapper jsonMapper,
                                AuditLogService auditLogs) {
        this.configurations = configurations;
        this.versions = versions;
        this.devices = devices;
        this.jsonMapper = jsonMapper;
        this.auditLogs = auditLogs;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ConfigurationResponse create(Long deviceId, ConfigurationRequest request) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " was not found"));
        validateContent(request.configurationContent(), request.configurationFormat());
        Configuration configuration = configurations.save(new Configuration(device, request.configurationName(),
                request.description(), request.configurationContent(), request.configurationFormat(),
                AuthenticatedUser.name()));
        versions.save(new ConfigurationVersion(configuration, 1, request.configurationContent(),
                request.configurationFormat(), request.changeDescription(), AuthenticatedUser.name()));
        auditLogs.record("CONFIGURATION_CREATED", "CONFIGURATION", configuration.getId().toString(),
                "Created configuration " + configuration.getConfigurationName());
        auditLogs.record("VERSION_CREATED", "CONFIGURATION", configuration.getId().toString(),
                "Created configuration version 1");
        return ConfigurationResponse.from(configuration);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<ConfigurationResponse> listForDevice(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " was not found");
        }
        return configurations.findByDeviceIdOrderByCreatedAtDesc(deviceId).stream()
                .map(ConfigurationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public ConfigurationResponse get(Long id) {
        return ConfigurationResponse.from(findConfiguration(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ConfigurationResponse update(Long id, ConfigurationChangeRequest request) {
        Configuration configuration = findConfiguration(id);
        validateContent(request.configurationContent(), request.configurationFormat());
        configuration.revise(request.description(), request.configurationContent(), request.configurationFormat());
        configurations.save(configuration);
        versions.save(new ConfigurationVersion(configuration, configuration.getCurrentVersion(),
                request.configurationContent(), request.configurationFormat(),
                request.changeDescription(), AuthenticatedUser.name()));
        auditLogs.record("CONFIGURATION_UPDATED", "CONFIGURATION", id.toString(),
                "Updated configuration " + configuration.getConfigurationName());
        auditLogs.record("VERSION_CREATED", "CONFIGURATION", id.toString(),
                "Created configuration version " + configuration.getCurrentVersion());
        return ConfigurationResponse.from(configuration);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void delete(Long id) {
        Configuration configuration = findConfiguration(id);
        configurations.delete(configuration);
        auditLogs.record("CONFIGURATION_DELETED", "CONFIGURATION", id.toString(),
                "Deleted configuration " + configuration.getConfigurationName());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ConfigurationVersionResponse createVersion(Long id, ConfigurationChangeRequest request) {
        Configuration configuration = findConfiguration(id);
        validateContent(request.configurationContent(), request.configurationFormat());
        configuration.revise(request.description(), request.configurationContent(), request.configurationFormat());
        configurations.save(configuration);
        ConfigurationVersionResponse response = ConfigurationVersionResponse.from(versions.save(new ConfigurationVersion(configuration,
                configuration.getCurrentVersion(), request.configurationContent(), request.configurationFormat(),
                request.changeDescription(), AuthenticatedUser.name())));
        auditLogs.record("VERSION_CREATED", "CONFIGURATION", id.toString(),
                "Created configuration version " + response.versionNumber());
        return response;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<ConfigurationVersionResponse> listVersions(Long id) {
        findConfiguration(id);
        return versions.findByConfigurationIdOrderByVersionNumberDesc(id).stream()
                .map(ConfigurationVersionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public ConfigurationVersionResponse getVersion(Long id, int versionNumber) {
        return ConfigurationVersionResponse.from(findVersion(id, versionNumber));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ConfigurationVersionResponse rollback(Long id, int versionNumber) {
        Configuration configuration = findConfiguration(id);
        ConfigurationVersion target = findVersion(id, versionNumber);
        configuration.revise(configuration.getDescription(), target.getConfigurationContent(),
                target.getConfigurationFormat());
        configurations.save(configuration);
        ConfigurationVersionResponse response = ConfigurationVersionResponse.from(versions.save(new ConfigurationVersion(configuration,
                configuration.getCurrentVersion(), target.getConfigurationContent(),
                target.getConfigurationFormat(), "Rollback to version " + versionNumber,
                AuthenticatedUser.name())));
        auditLogs.record("CONFIGURATION_ROLLED_BACK", "CONFIGURATION", id.toString(),
                "Rolled back configuration to source version " + versionNumber
                        + " as version " + response.versionNumber());
        auditLogs.record("VERSION_CREATED", "CONFIGURATION", id.toString(),
                "Created rollback version " + response.versionNumber());
        return response;
    }

    private Configuration findConfiguration(Long id) {
        return configurations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration " + id + " was not found"));
    }

    private ConfigurationVersion findVersion(Long id, int versionNumber) {
        if (versionNumber < 1) {
            throw new IllegalArgumentException("Version number must be positive");
        }
        return versions.findByConfigurationIdAndVersionNumber(id, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Version " + versionNumber + " for configuration " + id + " was not found"));
    }

    private void validateContent(String content, ConfigurationFormat format) {
        try {
            if (format == ConfigurationFormat.JSON) {
                jsonMapper.reader()
                        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                        .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                        .readTree(content);
            } else if (format == ConfigurationFormat.YAML) {
                yamlMapper.reader()
                        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                        .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                        .readTree(content);
            }
        } catch (JsonProcessingException exception) {
            throw new InvalidConfigurationException("Configuration content is not valid " + format, exception);
        }
    }
}
