package com.netconfighub.configuration;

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
import java.time.Instant;

@Entity
@Table(name = "configuration_versions")
public class ConfigurationVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "configuration_id", nullable = false)
    private Configuration configuration;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "configuration_content", nullable = false, columnDefinition = "TEXT", updatable = false)
    private String configurationContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "configuration_format", nullable = false, length = 16, updatable = false)
    private ConfigurationFormat configurationFormat;

    @Column(name = "change_description", length = 1000, updatable = false)
    private String changeDescription;

    @Column(name = "created_by", nullable = false, length = 120, updatable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ConfigurationVersion() {
    }

    public ConfigurationVersion(Configuration configuration, int versionNumber, String content,
                                ConfigurationFormat format, String changeDescription, String createdBy) {
        this.configuration = configuration;
        this.versionNumber = versionNumber;
        this.configurationContent = content;
        this.configurationFormat = format;
        this.changeDescription = changeDescription;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Configuration getConfiguration() { return configuration; }
    public int getVersionNumber() { return versionNumber; }
    public String getConfigurationContent() { return configurationContent; }
    public ConfigurationFormat getConfigurationFormat() { return configurationFormat; }
    public String getChangeDescription() { return changeDescription; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
