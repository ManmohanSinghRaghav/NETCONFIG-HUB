CREATE TABLE configurations (
    id BIGSERIAL PRIMARY KEY,
    device_id BIGINT NOT NULL REFERENCES devices(id) ON DELETE RESTRICT,
    configuration_name VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    configuration_content TEXT NOT NULL,
    configuration_format VARCHAR(16) NOT NULL,
    current_version INTEGER NOT NULL,
    created_by VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_configuration_device_name UNIQUE (device_id, configuration_name)
);

CREATE TABLE configuration_versions (
    id BIGSERIAL PRIMARY KEY,
    configuration_id BIGINT NOT NULL REFERENCES configurations(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    configuration_content TEXT NOT NULL,
    configuration_format VARCHAR(16) NOT NULL,
    change_description VARCHAR(1000),
    created_by VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_configuration_version UNIQUE (configuration_id, version_number)
);

CREATE INDEX idx_configurations_device_id ON configurations (device_id);
CREATE INDEX idx_configuration_versions_config_id ON configuration_versions (configuration_id);
