package com.netconfighub.configuration;

import com.netconfighub.device.Device;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "configurations")
public class Configuration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Column(name = "configuration_name", nullable = false, length = 160)
    private String configurationName;

    @Column(length = 1000)
    private String description;

    @Column(name = "configuration_content", nullable = false, columnDefinition = "TEXT")
    private String configurationContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "configuration_format", nullable = false, length = 16)
    private ConfigurationFormat configurationFormat;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "created_by", nullable = false, length = 120)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "row_version", nullable = false)
    private long rowVersion;

    protected Configuration() {
    }

    public Configuration(Device device, String configurationName, String description, String content,
                         ConfigurationFormat format, String createdBy) {
        this.device = device;
        this.configurationName = configurationName;
        this.description = description;
        this.configurationContent = content;
        this.configurationFormat = format;
        this.createdBy = createdBy;
        this.currentVersion = 1;
        this.createdAt = this.updatedAt = Instant.now();
    }

    public void revise(String description, String content, ConfigurationFormat format) {
        this.description = description;
        this.configurationContent = content;
        this.configurationFormat = format;
        this.currentVersion++;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Device getDevice() { return device; }
    public String getConfigurationName() { return configurationName; }
    public String getDescription() { return description; }
    public String getConfigurationContent() { return configurationContent; }
    public ConfigurationFormat getConfigurationFormat() { return configurationFormat; }
    public int getCurrentVersion() { return currentVersion; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
