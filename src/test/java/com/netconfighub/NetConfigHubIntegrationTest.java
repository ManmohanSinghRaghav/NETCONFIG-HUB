package com.netconfighub;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class NetConfigHubIntegrationTest {
    private static final String ADMIN_PASSWORD = "integration-admin-password";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:17.5")
                    .withDatabaseName("netconfig_test")
                    .withUsername("netconfig_test")
                    .withPassword("test_password");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("security.jwt.secret", () -> "integration-test-jwt-signing-secret-32-bytes-minimum");
        registry.add("INITIAL_ADMIN_USERNAME", () -> "integration-admin");
        registry.add("INITIAL_ADMIN_EMAIL", () -> "integration-admin@example.test");
        registry.add("INITIAL_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
    }

    @Test
    void authenticatesAndPersistsDeviceConfigurationVersionDiffAndRollback() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/devices"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"integration-operator","email":"integration-operator@example.test",
                                 "password":"integration-operator-password"}
                                """))
                .andExpect(status().isCreated());
        MvcResult viewerLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"integration-operator","password":"integration-operator-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String operatorToken = objectMapper.readTree(viewerLogin.getResponse().getContentAsString())
                .path("accessToken").asText();
        mockMvc.perform(post("/api/v1/devices")
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"integration-admin","password":"%s"}
                                """.formatted(ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .path("accessToken").asText();

        MvcResult deviceResult = mockMvc.perform(post("/api/v1/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"integration-router","hostname":"integration-router.test",
                                 "ipAddress":"192.0.2.200","deviceType":"ROUTER","status":"ACTIVE"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long deviceId = objectMapper.readTree(deviceResult.getResponse().getContentAsString())
                .path("id").asLong();

        MvcResult usersResult = mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode userList = objectMapper.readTree(usersResult.getResponse().getContentAsString())
                .path("content");
        long operatorId = -1;
        long administratorId = -1;
        for (JsonNode user : userList) {
            if ("integration-operator".equals(user.path("username").asText())) {
                operatorId = user.path("id").asLong();
            } else if ("integration-admin".equals(user.path("username").asText())) {
                administratorId = user.path("id").asLong();
            }
        }
        org.assertj.core.api.Assertions.assertThat(operatorId).isPositive();
        org.assertj.core.api.Assertions.assertThat(administratorId).isPositive();
        mockMvc.perform(put("/api/v1/users/{id}/role", operatorId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"OPERATOR\"}"))
                .andExpect(status().isOk());

        MvcResult configResult = mockMvc.perform(post("/api/v1/devices/{deviceId}/configurations", deviceId)
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"configurationName":"running","description":"initial",
                                 "configurationContent":"{\\"interface\\":\\"eth0\\",\\"enabled\\":true}",
                                 "configurationFormat":"JSON","changeDescription":"create"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long configurationId = objectMapper.readTree(configResult.getResponse().getContentAsString())
                .path("id").asLong();

        mockMvc.perform(put("/api/v1/users/{id}/role", operatorId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"VIEWER\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/configurations/{id}/versions", configurationId)
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"denied","configurationContent":"{}",
                                 "configurationFormat":"JSON","changeDescription":"denied"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/configurations/{id}", configurationId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"updated",
                                 "configurationContent":"{\\"interface\\":\\"eth1\\",\\"enabled\\":true}",
                                 "configurationFormat":"JSON","changeDescription":"interface update"}
                                """))
                .andExpect(status().isOk());

        MvcResult diff = mockMvc.perform(get("/api/v1/configurations/{id}/diff", configurationId)
                        .param("fromVersion", "1")
                        .param("toVersion", "2")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode differences = objectMapper.readTree(diff.getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(differences.toString())
                .contains("/interface", "MODIFIED");

        MvcResult rollback = mockMvc.perform(post("/api/v1/configurations/{id}/rollback/{versionNumber}",
                                configurationId, 1)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(objectMapper
                        .readTree(rollback.getResponse().getContentAsString()).path("versionNumber").asInt())
                .isEqualTo(3);

        MvcResult versions = mockMvc.perform(get("/api/v1/configurations/{id}/versions", configurationId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode versionList = objectMapper.readTree(versions.getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(versionList).hasSize(3);
        org.assertj.core.api.Assertions.assertThat(versionList.get(0).path("versionNumber").asInt()).isEqualTo(3);

        mockMvc.perform(put("/api/v1/users/{id}/role", operatorId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/{id}/role", administratorId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"VIEWER\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/{id}/role", operatorId)
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"VIEWER\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk());
    }
}
