package com.quizgame.service;

import com.quizgame.entity.AdminAuditLog;
import com.quizgame.repository.AdminAuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Records administrative actions for accountability without logging secrets.
 */
@Service
public class AuditService {

    private final AdminAuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditService(AdminAuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @Transactional
    public void record(String actorUsername, String action, String targetType, String targetId, String details) {
        AdminAuditLog entry = new AdminAuditLog(
                actorUsername,
                action,
                targetType,
                targetId,
                details,
                Instant.now(clock)
        );
        auditLogRepository.save(entry);
    }
}
