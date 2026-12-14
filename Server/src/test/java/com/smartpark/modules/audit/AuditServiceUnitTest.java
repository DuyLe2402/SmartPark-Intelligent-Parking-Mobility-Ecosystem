package com.smartpark.modules.audit;

import com.smartpark.common.config.RequestIdFilter;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.audit.domain.AuditLogEntity;
import com.smartpark.modules.audit.infrastructure.AuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditServiceUnitTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void recordPersistsAuditLogWithTimestampAndRequestId() {
        AuditLogRepository repo = mock(AuditLogRepository.class);
        Instant now = Instant.parse("2026-12-15T00:10:00Z");
        AuditService service = new AuditService(repo, Clock.fixed(now, ZoneOffset.UTC));

        UUID requestId = UUID.randomUUID();
        MDC.put(RequestIdFilter.MDC_KEY, requestId.toString());

        UUID actorId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        service.record(
                actorId,
                lotId,
                "LOT_CAPACITY_UPDATED",
                "LOT_CAPACITY",
                entityId,
                Map.of("capacity", 50),
                Map.of("capacity", 80),
                "Expanded parking deck"
        );

        ArgumentCaptor<AuditLogEntity> captor = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(repo).save(captor.capture());

        AuditLogEntity saved = captor.getValue();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isEqualTo(now);
        assertThat(saved.getActorId()).isEqualTo(actorId);
        assertThat(saved.getLotId()).isEqualTo(lotId);
        assertThat(saved.getAction()).isEqualTo("LOT_CAPACITY_UPDATED");
        assertThat(saved.getEntityType()).isEqualTo("LOT_CAPACITY");
        assertThat(saved.getEntityId()).isEqualTo(entityId);
        assertThat(saved.getRequestId()).isEqualTo(requestId);
    }
}
