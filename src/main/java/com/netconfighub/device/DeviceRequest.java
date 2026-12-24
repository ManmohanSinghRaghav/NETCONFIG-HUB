package com.netconfighub.device;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DeviceRequest(
        @NotBlank @Size(max = 120) String deviceName,
        @NotBlank @Size(max = 255) String hostname,
        @NotBlank @Size(max = 45) String ipAddress,
        @NotNull DeviceType deviceType,
        @Size(max = 120) String vendor,
        @Size(max = 120) String model,
        @Size(max = 255) String location,
        @NotNull DeviceStatus status) {
}
