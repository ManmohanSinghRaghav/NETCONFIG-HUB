package com.netconfighub.audit;

import java.time.Instant;

public record AuditLogResponse(Long id, Long userId, String username, String action, String resourceType,
                               String resourceId, String description, Instant occurredAt, AuditResult result) {
    static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getUser() == null ? null : log.getUser().getId(),
                log.getUser() == null ? null : log.getUser().getUsername(), log.getAction(),
                log.getResourceType(), log.getResourceId(), log.getDescription(), log.getOccurredAt(),
                log.getResult());
    }
}
