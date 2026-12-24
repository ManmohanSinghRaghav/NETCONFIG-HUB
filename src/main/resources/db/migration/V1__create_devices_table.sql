CREATE TABLE devices (
    id BIGSERIAL PRIMARY KEY,
    device_name VARCHAR(120) NOT NULL,
    hostname VARCHAR(255) NOT NULL UNIQUE,
    ip_address VARCHAR(45) NOT NULL UNIQUE,
    device_type VARCHAR(32) NOT NULL,
    vendor VARCHAR(120),
    model VARCHAR(120),
    location VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_devices_type ON devices (device_type);
CREATE INDEX idx_devices_status ON devices (status);
