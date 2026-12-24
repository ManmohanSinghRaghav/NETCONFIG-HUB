package com.netconfighub.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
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

    private ConfigurationService service;

    @BeforeEach
    void setUp() {
        service = new ConfigurationService(configurations, versions, devices, new ObjectMapper());
        when(configurations.save(any(Configuration.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versions.save(any(ConfigurationVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void rollbackCreatesNewVersionWithoutChangingHistory() {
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
}
