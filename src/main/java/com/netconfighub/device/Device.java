package com.netconfighub.device;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "devices")
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_name", nullable = false, length = 120)
    private String deviceName;

    @Column(nullable = false, unique = true)
    private String hostname;

    @Column(name = "ip_address", nullable = false, unique = true, length = 45)
    private String ipAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 32)
    private DeviceType deviceType;

    private String vendor;
    private String model;
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeviceStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Device() {
    }

    public Device(String deviceName, String hostname, String ipAddress, DeviceType deviceType,
                  String vendor, String model, String location, DeviceStatus status) {
        this.deviceName = deviceName;
        this.hostname = hostname;
        this.ipAddress = ipAddress;
        this.deviceType = deviceType;
        this.vendor = vendor;
        this.model = model;
        this.location = location;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void update(String deviceName, String hostname, String ipAddress, DeviceType deviceType,
                       String vendor, String model, String location, DeviceStatus status) {
        this.deviceName = deviceName;
        this.hostname = hostname;
        this.ipAddress = ipAddress;
        this.deviceType = deviceType;
        this.vendor = vendor;
        this.model = model;
        this.location = location;
        this.status = status;
    }

    public Long getId() { return id; }
    public String getDeviceName() { return deviceName; }
    public String getHostname() { return hostname; }
    public String getIpAddress() { return ipAddress; }
    public DeviceType getDeviceType() { return deviceType; }
    public String getVendor() { return vendor; }
    public String getModel() { return model; }
    public String getLocation() { return location; }
    public DeviceStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
