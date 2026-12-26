package com.netconfighub.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.netconfighub.audit.AuditLogService;
import com.netconfighub.device.Device;
import com.netconfighub.device.DeviceRepository;
import com.netconfighub.device.DeviceStatus;
import com.netconfighub.device.DeviceType;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConfigurationServiceTest {
    @Mock
    private ConfigurationRepository configurations;
    @Mock
    private ConfigurationVersionRepository versions;
    @Mock
    private DeviceRepository devices;
    @Mock
    private AuditLogService auditLogs;

    private ConfigurationService service;

    @BeforeEach
    void setUp() {
        service = new ConfigurationService(configurations, versions, devices, new ObjectMapper(), auditLogs);
    }

    @Test
    void rollbackCreatesNewVersionWithoutChangingHistory() {
        when(configurations.save(any(Configuration.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versions.save(any(ConfigurationVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Device device = new Device("edge", "edge.example", "192.0.2.1", DeviceType.ROUTER,
                null, null, null, DeviceStatus.ACTIVE);
        Configuration configuration = new Configuration(device, "running", null,
                "{\"value\":2}", ConfigurationFormat.JSON, "operator");
        configuration.revise(null, "{\"value\":3}", ConfigurationFormat.JSON);
        ConfigurationVersion firstVersion = new ConfigurationVersion(configuration, 1,
                "{\"value\":1}", ConfigurationFormat.JSON, "initial", "operator");
        when(configurations.findById(50L)).thenReturn(Optional.of(configuration));
        when(versions.findByConfigurationIdAndVersionNumber(50L, 1)).thenReturn(Optional.of(firstVersion));

        ConfigurationVersionResponse rollback = service.rollback(50L, 1);

        assertThat(rollback.versionNumber()).isEqualTo(3);
        assertThat(rollback.configurationContent()).isEqualTo("{\"value\":1}");
        assertThat(rollback.changeDescription()).isEqualTo("Rollback to version 1");
        assertThat(configuration.getCurrentVersion()).isEqualTo(3);
        assertThat(configuration.getConfigurationContent()).isEqualTo("{\"value\":1}");
    }

    @Test
    void rejectsTrailingJsonContentBeforeSavingConfiguration() {
        when(devices.findById(1L)).thenReturn(Optional.of(new Device("edge", "edge.example",
                "192.0.2.1", DeviceType.ROUTER, null, null, null, DeviceStatus.ACTIVE)));
        ConfigurationRequest request = new ConfigurationRequest("running", null,
                "{\"valid\":true} {\"extra\":true}", ConfigurationFormat.JSON, null);

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(com.netconfighub.common.InvalidConfigurationException.class);
        verify(configurations, never()).save(any(Configuration.class));
    }

    @Test
    void rejectsDuplicateJsonKeys() {
        when(devices.findById(1L)).thenReturn(Optional.of(new Device("edge", "edge.example",
                "192.0.2.1", DeviceType.ROUTER, null, null, null, DeviceStatus.ACTIVE)));
        ConfigurationRequest request = new ConfigurationRequest("running", null,
                "{\"enabled\":true,\"enabled\":false}", ConfigurationFormat.JSON, null);

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(com.netconfighub.common.InvalidConfigurationException.class);
        verify(configurations, never()).save(any(Configuration.class));
    }

    @Test
    void rejectsDuplicateYamlKeys() {
        when(devices.findById(1L)).thenReturn(Optional.of(new Device("edge", "edge.example",
                "192.0.2.1", DeviceType.ROUTER, null, null, null, DeviceStatus.ACTIVE)));
        ConfigurationRequest request = new ConfigurationRequest("running", null,
                "enabled: true\nenabled: false\n", ConfigurationFormat.YAML, null);

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(com.netconfighub.common.InvalidConfigurationException.class);
        verify(configurations, never()).save(any(Configuration.class));
    }
}
