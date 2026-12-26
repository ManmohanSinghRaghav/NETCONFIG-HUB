package com.netconfighub.device;

import java.time.Instant;

public record DeviceResponse(
        Long id,
        String deviceName,
        String hostname,
        String ipAddress,
        DeviceType deviceType,
        String vendor,
        String model,
        String location,
        DeviceStatus status,
        Instant createdAt,
        Instant updatedAt) {

    static DeviceResponse from(Device device) {
        return new DeviceResponse(device.getId(), device.getDeviceName(), device.getHostname(),
                device.getIpAddress(), device.getDeviceType(), device.getVendor(), device.getModel(),
                device.getLocation(), device.getStatus(), device.getCreatedAt(), device.getUpdatedAt());
    }
}
