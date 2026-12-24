package com.netconfighub.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.netconfighub.audit.AuditLogService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    private UserRepository repository;
    @Mock
    private AuditLogService auditLogs;

    @InjectMocks
    private UserService service;

    @Test
    void locksAdministratorsBeforeDemotion() {
        UserAccount administrator = new UserAccount("admin1", "admin1@example.test", "hash", UserRole.ADMIN);
        UserAccount otherAdministrator = new UserAccount("admin2", "admin2@example.test", "hash", UserRole.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(administrator));
        when(repository.lockUsersByRole(UserRole.ADMIN)).thenReturn(List.of(administrator, otherAdministrator));
        when(repository.countByRole(UserRole.ADMIN)).thenReturn(2L);

        UserResponse response = service.changeRole(1L, UserRole.OPERATOR);

        assertThat(response.role()).isEqualTo(UserRole.OPERATOR);
        verify(repository).lockUsersByRole(UserRole.ADMIN);
    }

    @Test
    void preventsDemotionOfTheLastAdministrator() {
        UserAccount administrator = new UserAccount("admin1", "admin1@example.test", "hash", UserRole.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(administrator));
        when(repository.lockUsersByRole(UserRole.ADMIN)).thenReturn(List.of(administrator));
        when(repository.countByRole(UserRole.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> service.changeRole(1L, UserRole.VIEWER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("administrator");
        assertThat(administrator.getRole()).isEqualTo(UserRole.ADMIN);
        verify(auditLogs, never()).record(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
