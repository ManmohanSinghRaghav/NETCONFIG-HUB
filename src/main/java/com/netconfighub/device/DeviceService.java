package com.netconfighub.device;

import com.netconfighub.common.DuplicateResourceException;
import com.netconfighub.common.ResourceNotFoundException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DeviceService {
    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    public DeviceResponse create(DeviceRequest request) {
        validateIp(request.ipAddress());
        ensureUnique(request, null);
        return DeviceResponse.from(repository.save(new Device(request.deviceName(), request.hostname(),
                request.ipAddress(), request.deviceType(), request.vendor(), request.model(),
                request.location(), request.status())));
    }

    @Transactional(readOnly = true)
    public Page<DeviceResponse> list(String hostname, DeviceType type, DeviceStatus status, Pageable pageable) {
        Specification<Device> specification = (root, query, builder) -> builder.conjunction();
        if (hostname != null && !hostname.isBlank()) {
            specification = specification.and((root, query, builder) ->
                    builder.like(builder.lower(root.get("hostname")), "%" + escapeLike(hostname.toLowerCase()) + "%", '\\'));
        }
        if (type != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("deviceType"), type));
        }
        if (status != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }
        return repository.findAll(specification, pageable).map(DeviceResponse::from);
    }

    @Transactional(readOnly = true)
    public DeviceResponse get(Long id) {
        return DeviceResponse.from(find(id));
    }

    public DeviceResponse update(Long id, DeviceRequest request) {
        Device device = find(id);
        validateIp(request.ipAddress());
        ensureUnique(request, id);
        device.update(request.deviceName(), request.hostname(), request.ipAddress(), request.deviceType(),
                request.vendor(), request.model(), request.location(), request.status());
        return DeviceResponse.from(repository.save(device));
    }

    public void delete(Long id) {
        repository.delete(find(id));
    }

    private Device find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + id + " was not found"));
    }

    private void ensureUnique(DeviceRequest request, Long id) {
        boolean duplicateHostname = id == null
                ? repository.existsByHostnameIgnoreCase(request.hostname())
                : repository.existsByHostnameIgnoreCaseAndIdNot(request.hostname(), id);
        boolean duplicateIp = id == null
                ? repository.existsByIpAddress(request.ipAddress())
                : repository.existsByIpAddressAndIdNot(request.ipAddress(), id);
        if (duplicateHostname || duplicateIp) {
            throw new DuplicateResourceException("A device with this hostname or IP address already exists");
        }
    }

    private void validateIp(String address) {
        try {
            if (address.contains(":")) {
                if (!(InetAddress.getByName(address) instanceof java.net.Inet6Address)) {
                    throw new UnknownHostException();
                }
            } else {
                String[] octets = address.split("\\.", -1);
                if (octets.length != 4) {
                    throw new UnknownHostException();
                }
                for (String octet : octets) {
                    if (octet.isEmpty() || !octet.chars().allMatch(Character::isDigit)
                            || Integer.parseInt(octet) > 255) {
                        throw new UnknownHostException();
                    }
                }
            }
        } catch (UnknownHostException | NumberFormatException exception) {
            throw new IllegalArgumentException("IP address must be a valid IPv4 or IPv6 address");
        }
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
