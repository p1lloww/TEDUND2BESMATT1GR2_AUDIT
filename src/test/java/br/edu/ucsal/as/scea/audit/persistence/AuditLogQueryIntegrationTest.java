package br.edu.ucsal.as.scea.audit.persistence;

import br.edu.ucsal.as.scea.TestcontainersConfiguration;
import br.edu.ucsal.as.scea.audit.service.AuditLogQueryService;
import br.edu.ucsal.as.scea.audit.service.dto.AuditLogResponse;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Filters of the audit log query against the real PostgreSQL (AUD-03, RF022). Every log here has an
 * entity name of its own, so the logs written by other tests do not get in the way. Each test runs in
 * a transaction rolled back at the end: nothing is deleted (the log is immutable, AUD-02), it is
 * simply never committed.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuditLogQueryIntegrationTest {

    private final String entity = "AuditQueryTest" + UUID.randomUUID().toString().substring(0, 8);
    private final UUID ana = UUID.randomUUID();
    private final UUID bruno = UUID.randomUUID();
    private final UUID record = UUID.randomUUID();

    @Autowired
    private AuditLogRepository logs;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AuditLogQueryService service;

    @BeforeEach
    void logs() {
        // Bahia is UTC-3: 10/10 02:30Z is still 09/10 in Salvador; 11/10 02:59Z is still 10/10.
        log(ana, "2026-10-10T02:30:00Z", OperationType.CREATE, record);
        log(ana, "2026-10-10T12:00:00Z", OperationType.UPDATE, record);
        log(bruno, "2026-10-11T02:59:00Z", OperationType.DEACTIVATE, record);
        log(bruno, "2026-10-11T03:00:00Z", OperationType.UPDATE, UUID.randomUUID());
        entityManager.flush();
    }

    @Test
    void entityNameIgnoresCaseAndTheMostRecentComesFirst() {
        PageResponse<AuditLogResponse> page = search(null, null, null, null, entity.toUpperCase(), null);

        assertThat(page.totalElements()).isEqualTo(4);
        assertThat(page.content()).extracting(AuditLogResponse::occurredAt)
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void periodTakesWholeDaysOfTheInstitutionTimeZone() {
        LocalDate october10 = LocalDate.of(2026, 10, 10);

        assertThat(search(october10, october10, null, null, entity, null).content())
                .extracting(AuditLogResponse::operationType)
                .containsExactly(OperationType.DEACTIVATE, OperationType.UPDATE);
        assertThat(search(null, LocalDate.of(2026, 10, 9), null, null, entity, null).totalElements()).isEqualTo(1);
        assertThat(search(LocalDate.of(2026, 10, 11), null, null, null, entity, null).totalElements()).isEqualTo(1);
    }

    @Test
    void filtersByUserOperationAndRecordAddUp() {
        assertThat(search(null, null, ana, null, entity, null).totalElements()).isEqualTo(2);
        assertThat(search(null, null, null, OperationType.UPDATE, entity, null).totalElements()).isEqualTo(2);
        assertThat(search(null, null, bruno, OperationType.UPDATE, entity, null).totalElements()).isEqualTo(1);
        assertThat(search(null, null, null, null, entity, record).totalElements()).isEqualTo(3);
    }

    @Test
    void theEntityAppearsAmongTheEntityTypes() {
        assertThat(service.entityTypes()).contains(entity).doesNotHaveDuplicates();
    }

    private PageResponse<AuditLogResponse> search(LocalDate from, LocalDate to, UUID accountId,
                                                  OperationType operationType, String entityType, UUID entityId) {
        return service.search(from, to, accountId, operationType, entityType, entityId, 0, 20);
    }

    /** Written as the consumer of the RabbitMQ writes it (AUD-02). */
    private void log(UUID account, String at, OperationType type, UUID entityId) {
        logs.save(AuditLog.record(UUID.randomUUID(), account, Instant.parse(at), type, entity, entityId,
                Map.of(), Map.of("status", "ACTIVE")));
    }
}
