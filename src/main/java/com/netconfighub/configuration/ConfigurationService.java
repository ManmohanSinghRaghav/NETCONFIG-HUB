package com.netconfighub.configuration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.netconfighub.common.InvalidConfigurationException;
import com.netconfighub.common.ResourceNotFoundException;
import com.netconfighub.device.Device;
import com.netconfighub.device.DeviceRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ConfigurationService {
    private static final String SYSTEM_USER = "system";

    private final ConfigurationRepository configurations;
    private final ConfigurationVersionRepository versions;
    private final DeviceRepository devices;
    private final ObjectMapper jsonMapper;
    private final YAMLMapper yamlMapper = new YAMLMapper();

    public ConfigurationService(ConfigurationRepository configurations,
                                ConfigurationVersionRepository versions,
                                DeviceRepository devices,
                                ObjectMapper jsonMapper) {
        this.configurations = configurations;
        this.versions = versions;
        this.devices = devices;
        this.jsonMapper = jsonMapper;
    }

    public ConfigurationResponse create(Long deviceId, ConfigurationRequest request) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " was not found"));
        validateContent(request.configurationContent(), request.configurationFormat());
        Configuration configuration = configurations.save(new Configuration(device, request.configurationName(),
                request.description(), request.configurationContent(), request.configurationFormat(), SYSTEM_USER));
        versions.save(new ConfigurationVersion(configuration, 1, request.configurationContent(),
                request.configurationFormat(), request.changeDescription(), SYSTEM_USER));
        return ConfigurationResponse.from(configuration);
    }

    @Transactional(readOnly = true)
    public List<ConfigurationResponse> listForDevice(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " was not found");
        }
        return configurations.findByDeviceIdOrderByCreatedAtDesc(deviceId).stream()
                .map(ConfigurationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ConfigurationResponse get(Long id) {
        return ConfigurationResponse.from(findConfiguration(id));
    }

    public ConfigurationResponse update(Long id, ConfigurationChangeRequest request) {
        Configuration configuration = findConfiguration(id);
        validateContent(request.configurationContent(), request.configurationFormat());
        configuration.revise(request.description(), request.configurationContent(), request.configurationFormat());
        configurations.save(configuration);
        versions.save(new ConfigurationVersion(configuration, configuration.getCurrentVersion(),
                request.configurationContent(), request.configurationFormat(),
                request.changeDescription(), SYSTEM_USER));
        return ConfigurationResponse.from(configuration);
    }

    public void delete(Long id) {
        configurations.delete(findConfiguration(id));
    }

    public ConfigurationVersionResponse createVersion(Long id, ConfigurationChangeRequest request) {
        Configuration configuration = findConfiguration(id);
        validateContent(request.configurationContent(), request.configurationFormat());
        configuration.revise(request.description(), request.configurationContent(), request.configurationFormat());
        configurations.save(configuration);
        return ConfigurationVersionResponse.from(versions.save(new ConfigurationVersion(configuration,
                configuration.getCurrentVersion(), request.configurationContent(), request.configurationFormat(),
                request.changeDescription(), SYSTEM_USER)));
    }

    @Transactional(readOnly = true)
    public List<ConfigurationVersionResponse> listVersions(Long id) {
        findConfiguration(id);
        return versions.findByConfigurationIdOrderByVersionNumberDesc(id).stream()
                .map(ConfigurationVersionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ConfigurationVersionResponse getVersion(Long id, int versionNumber) {
        return ConfigurationVersionResponse.from(findVersion(id, versionNumber));
    }

    public ConfigurationVersionResponse rollback(Long id, int versionNumber) {
        Configuration configuration = findConfiguration(id);
        ConfigurationVersion target = findVersion(id, versionNumber);
        configuration.revise(configuration.getDescription(), target.getConfigurationContent(),
                target.getConfigurationFormat());
        configurations.save(configuration);
        return ConfigurationVersionResponse.from(versions.save(new ConfigurationVersion(configuration,
                configuration.getCurrentVersion(), target.getConfigurationContent(),
                target.getConfigurationFormat(), "Rollback to version " + versionNumber, SYSTEM_USER)));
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
                jsonMapper.readTree(content);
            } else if (format == ConfigurationFormat.YAML) {
                yamlMapper.readTree(content);
            }
        } catch (JsonProcessingException exception) {
            throw new InvalidConfigurationException("Configuration content is not valid " + format, exception);
        }
    }
}
