package com.smartpark.modules.audit.application;

import com.smartpark.common.config.RequestIdFilter;
import com.smartpark.modules.audit.domain.AuditLogEntity;
import com.smartpark.modules.audit.infrastructure.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/**
 * Application service for recording append-only audit trails (SRS BE-02, BE-13).
 * Never pass raw passwords, PINs, OTPs, or tokens in beforeData/afterData.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditService(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @Transactional
    public void record(UUID actorId,
                       UUID lotId,
                       String action,
                       String entityType,
                       UUID entityId,
                       Map<String, Object> beforeData,
                       Map<String, Object> afterData,
                       String reason) {
        AuditLogEntity entry = new AuditLogEntity(
                UUID.randomUUID(),
                clock.instant(),
                actorId,
                lotId,
                action,
                entityType,
                entityId,
                beforeData,
                afterData,
                reason,
                RequestIdFilter.currentRequestUuid()
        );
        auditLogRepository.save(entry);
    }
}
