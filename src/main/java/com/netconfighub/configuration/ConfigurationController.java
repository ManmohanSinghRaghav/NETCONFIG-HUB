package com.netconfighub.configuration;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ConfigurationController {
    private final ConfigurationService service;
    private final ConfigurationDiffService diffService;

    public ConfigurationController(ConfigurationService service, ConfigurationDiffService diffService) {
        this.service = service;
        this.diffService = diffService;
    }

    @PostMapping("/api/v1/devices/{deviceId}/configurations")
    @ResponseStatus(HttpStatus.CREATED)
    public ConfigurationResponse create(@PathVariable Long deviceId,
                                        @Valid @RequestBody ConfigurationRequest request) {
        return service.create(deviceId, request);
    }

    @GetMapping("/api/v1/devices/{deviceId}/configurations")
    public List<ConfigurationResponse> listForDevice(@PathVariable Long deviceId) {
        return service.listForDevice(deviceId);
    }

    @GetMapping("/api/v1/configurations/{id}")
    public ConfigurationResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/api/v1/configurations/{id}")
    public ConfigurationResponse update(@PathVariable Long id,
                                        @Valid @RequestBody ConfigurationChangeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/v1/configurations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/api/v1/configurations/{id}/versions")
    public List<ConfigurationVersionResponse> versions(@PathVariable Long id) {
        return service.listVersions(id);
    }

    @GetMapping("/api/v1/configurations/{id}/versions/{versionNumber}")
    public ConfigurationVersionResponse version(@PathVariable Long id, @PathVariable int versionNumber) {
        return service.getVersion(id, versionNumber);
    }

    @PostMapping("/api/v1/configurations/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public ConfigurationVersionResponse createVersion(@PathVariable Long id,
                                                       @Valid @RequestBody ConfigurationChangeRequest request) {
        return service.createVersion(id, request);
    }

    @GetMapping("/api/v1/configurations/{id}/diff")
    public List<ConfigurationDifference> diff(@PathVariable Long id,
                                              @RequestParam int fromVersion,
                                              @RequestParam int toVersion) {
        return diffService.compare(id, fromVersion, toVersion);
    }

    @PostMapping("/api/v1/configurations/{id}/rollback/{versionNumber}")
    public ConfigurationVersionResponse rollback(@PathVariable Long id, @PathVariable int versionNumber) {
        return service.rollback(id, versionNumber);
    }
}
