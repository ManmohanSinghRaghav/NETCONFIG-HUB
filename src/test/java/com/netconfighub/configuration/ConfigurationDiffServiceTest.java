package com.netconfighub.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConfigurationDiffServiceTest {
    @Mock
    private ConfigurationService configurations;

    private ConfigurationDiffService diffService;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        diffService = new ConfigurationDiffService(configurations, mapper);
    }

    @Test
    void reportsNestedAddedRemovedModifiedUnchangedAndArrayValues() throws Exception {
        when(configurations.getVersion(10L, 1)).thenReturn(version(1,
                """
                {"router":{"name":"r1","port":null},"removed":7,"items":[1,2],"same":true}
                """));
        when(configurations.getVersion(10L, 2)).thenReturn(version(2,
                """
                {"router":{"name":"r1","port":4,"added":"x"},"items":[1,3,4],"same":true}
                """));

        List<ConfigurationDifference> differences = diffService.compare(10L, 1, 2);

        assertThat(differences).extracting(ConfigurationDifference::path).contains(
                "/router/name", "/router/port", "/router/added", "/removed",
                "/items/0", "/items/1", "/items/2", "/same");
        assertThat(difference(differences, "/router/name").changeType()).isEqualTo(DifferenceType.UNCHANGED);
        assertThat(difference(differences, "/router/port").changeType()).isEqualTo(DifferenceType.MODIFIED);
        assertThat(difference(differences, "/router/port").fromValue().isNull()).isTrue();
        assertThat(difference(differences, "/router/added").changeType()).isEqualTo(DifferenceType.ADDED);
        assertThat(difference(differences, "/removed").changeType()).isEqualTo(DifferenceType.REMOVED);
        assertThat(difference(differences, "/items/1").changeType()).isEqualTo(DifferenceType.MODIFIED);
        assertThat(difference(differences, "/items/2").changeType()).isEqualTo(DifferenceType.ADDED);
        assertThat(difference(differences, "/same").changeType()).isEqualTo(DifferenceType.UNCHANGED);
    }

    @Test
    void reportsEmptyJsonObjectsAsUnchanged() {
        when(configurations.getVersion(10L, 1)).thenReturn(version(1, "{}"));
        when(configurations.getVersion(10L, 2)).thenReturn(version(2, "{}"));

        assertThat(diffService.compare(10L, 1, 2))
                .containsExactly(new ConfigurationDifference("/", DifferenceType.UNCHANGED,
                        mapper.createObjectNode(), mapper.createObjectNode()));
    }

    @Test
    void rejectsNonJsonVersions() {
        when(configurations.getVersion(10L, 1)).thenReturn(new ConfigurationVersionResponse(
                1, "key: value", ConfigurationFormat.YAML, null, "system", Instant.now()));
        when(configurations.getVersion(10L, 2)).thenReturn(version(2, "{}"));

        assertThatThrownBy(() -> diffService.compare(10L, 1, 2))
                .isInstanceOf(com.netconfighub.common.InvalidConfigurationException.class)
                .hasMessageContaining("JSON");
    }

    private ConfigurationDifference difference(List<ConfigurationDifference> differences, String path) {
        return differences.stream().filter(item -> item.path().equals(path)).findFirst().orElseThrow();
    }

    private ConfigurationVersionResponse version(int number, String content) {
        return new ConfigurationVersionResponse(number, content, ConfigurationFormat.JSON,
                null, "system", Instant.now());
    }
}
