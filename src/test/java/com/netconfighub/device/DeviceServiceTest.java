package com.netconfighub.device;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.netconfighub.common.DuplicateResourceException;
import com.netconfighub.audit.AuditLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {
    @Mock
    private DeviceRepository repository;

    @Mock
    private AuditLogService auditLogs;

    @InjectMocks
    private DeviceService service;

    @Test
    void rejectsInvalidIpAddressBeforePersisting() {
        DeviceRequest request = new DeviceRequest("edge-1", "edge-1.example", "999.1.1.1",
                DeviceType.ROUTER, null, null, null, DeviceStatus.ACTIVE);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("IP address");
        verify(repository, never()).save(any());
    }

    @Test
    void preventsDuplicateHostnameOrIpRegistration() {
        DeviceRequest request = new DeviceRequest("edge-1", "edge-1.example", "192.0.2.1",
                DeviceType.ROUTER, null, null, null, DeviceStatus.ACTIVE);
        when(repository.existsByHostnameIgnoreCase(request.hostname())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(DuplicateResourceException.class);
        verify(repository, never()).save(any());
    }
}
