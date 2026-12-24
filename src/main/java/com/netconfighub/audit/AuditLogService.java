package com.netconfighub.audit;

import com.netconfighub.common.AuthenticatedUser;
import com.netconfighub.common.ResourceNotFoundException;
import com.netconfighub.user.UserAccount;
import com.netconfighub.user.UserRepository;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditLogService {
    private final AuditLogRepository logs;
    private final UserRepository users;

    public AuditLogService(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    public void record(String action, String resourceType, String resourceId, String description) {
        String username = AuthenticatedUser.name();
        UserAccount user = username.equals("system") ? null
                : users.findByUsernameIgnoreCase(username).orElse(null);
        recordForUser(user, action, resourceType, resourceId, description);
    }

    public void recordForUser(UserAccount user, String action, String resourceType,
                              String resourceId, String description) {
        logs.save(new AuditLog(user, action, resourceType, resourceId, description, AuditResult.SUCCESS));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void authenticationFailure() {
        logs.save(new AuditLog(null, "AUTHENTICATION_FAILED", "AUTH", null,
                "Authentication attempt failed", AuditResult.FAILURE));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<AuditLogResponse> list(Long userId, String action, Instant from, Instant to, Pageable pageable) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        Specification<AuditLog> specification = (root, query, builder) -> builder.conjunction();
        if (userId != null) {
            if (!users.existsById(userId)) {
                throw new ResourceNotFoundException("User " + userId + " was not found");
            }
            specification = specification.and((root, query, builder) ->
                    builder.equal(root.get("user").get("id"), userId));
        }
        if (action != null && !action.isBlank()) {
            specification = specification.and((root, query, builder) ->
                    builder.equal(root.get("action"), action));
        }
        if (from != null) {
            specification = specification.and((root, query, builder) ->
                    builder.greaterThanOrEqualTo(root.get("occurredAt"), from));
        }
        if (to != null) {
            specification = specification.and((root, query, builder) ->
                    builder.lessThanOrEqualTo(root.get("occurredAt"), to));
        }
        return logs.findAll(specification, pageable).map(AuditLogResponse::from);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public AuditLogResponse get(Long id) {
        return logs.findById(id).map(AuditLogResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log " + id + " was not found"));
    }
}
