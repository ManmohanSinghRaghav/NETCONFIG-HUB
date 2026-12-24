package com.netconfighub.device;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DeviceRepository extends JpaRepository<Device, Long>, JpaSpecificationExecutor<Device> {
    boolean existsByHostnameIgnoreCase(String hostname);
    boolean existsByIpAddress(String ipAddress);
    boolean existsByHostnameIgnoreCaseAndIdNot(String hostname, Long id);
    boolean existsByIpAddressAndIdNot(String ipAddress, Long id);
}
