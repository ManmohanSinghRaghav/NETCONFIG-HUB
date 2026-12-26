package com.netconfighub.user;

import com.netconfighub.common.ResourceNotFoundException;
import com.netconfighub.audit.AuditLogService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class UserService {
    private final UserRepository repository;
    private final AuditLogService auditLogs;

    public UserService(UserRepository repository, AuditLogService auditLogs) {
        this.repository = repository;
        this.auditLogs = auditLogs;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) {
        return repository.findAll(pageable).map(UserResponse::from);
    }

    public UserResponse changeRole(Long id, UserRole role) {
        UserAccount user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User " + id + " was not found"));
        if (user.getRole() == UserRole.ADMIN && role != UserRole.ADMIN) {
            repository.lockUsersByRole(UserRole.ADMIN);
            if (repository.countByRole(UserRole.ADMIN) == 1) {
                throw new IllegalArgumentException("At least one administrator must remain");
            }
        }
        user.changeRole(role);
        auditLogs.record("USER_ROLE_CHANGED", "USER", id.toString(),
                "Changed role for user " + user.getUsername());
        return UserResponse.from(user);
    }
}
