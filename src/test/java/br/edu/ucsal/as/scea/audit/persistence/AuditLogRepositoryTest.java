package br.edu.ucsal.as.scea.audit.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import br.edu.ucsal.as.scea.TestcontainersConfiguration;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import jakarta.persistence.EntityManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * The audit log against the real PostgreSQL (RF021, D08): an event published by any module becomes a
 * log, and the database refuses to change, delete or truncate it (AUD-02). Each test runs in a transaction that is
 * rolled back at the end, so the database is left as it was.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuditLogRepositoryTest {

    @Autowired
    private AuditLogRepository logs;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    /**
     * In the monolith the event reached the recorder in the same process; in the audit-service it arrives by RabbitMQ
     * (AUD-02, tested in AuditEventConsumerIntegrationTest). Here the log is written as the consumer writes it.
     */
    private AuditLog publishAndLoad(AuditEvent event) {
        logs.save(AuditLog.record(UUID.randomUUID(), event.userId(), event.occurredAt(), event.operationType(),
                event.entityType(), event.entityId(), event.oldValues(), event.newValues()));
        entityManager.flush();
        entityManager.clear();
        return logs.findAll().stream()
                .filter(log -> log.getEntityType().equals(event.entityType())
                        && log.getOccurredAt().equals(event.occurredAt()))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void publishedEventBecomesALogWithItsValues() {
        UUID user = UUID.randomUUID();
        UUID entity = UUID.randomUUID();
        Instant at = Instant.parse("2026-10-10T12:00:00Z");

        // The sensitive keys are dropped by the consumer before saving (AUD-02, AuditEventConsumerIntegrationTest).
        AuditLog log = publishAndLoad(new AuditEvent(user, at, OperationType.DEACTIVATE, "AuditTestEntity", entity,
                Map.of("status", "ACTIVE"), Map.of("status", "INACTIVE")));

        assertThat(log.getActorAccountId()).isEqualTo(user);
        assertThat(log.getEntityId()).isEqualTo(entity);
        assertThat(log.getOperationType()).isEqualTo(OperationType.DEACTIVATE);
        assertThat(log.getPreviousValues()).containsExactly(Map.entry("status", "ACTIVE"));
        assertThat(log.getNewValues()).containsExactly(Map.entry("status", "INACTIVE"));
    }

    @Test
    void logWithoutUserAndEntityIsAccepted() {
        Instant at = Instant.parse("2026-10-10T12:00:01Z");

        AuditLog log = publishAndLoad(new AuditEvent(null, at, OperationType.AUTHENTICATION, "AuditTestLogin", null,
                null, Map.of("result", "FAILURE")));

        assertThat(log.getActorAccountId()).isNull();
        assertThat(log.getEntityId()).isNull();
    }

    // ---------------------------------------------------------------- immutable (AUD-02, D08, RNF016)

    @Test
    void databaseRefusesToChangeALog() {
        savedLog("AuditTestUpdate");

        assertRefused(() -> jdbc.update("update scea.audit_log set entity_type = 'changed' where entity_type = ?",
                "AuditTestUpdate"));
    }

    @Test
    void databaseRefusesToDeleteALog() {
        savedLog("AuditTestDelete");

        assertRefused(() -> jdbc.update("delete from scea.audit_log where entity_type = ?", "AuditTestDelete"));
    }

    @Test
    void databaseRefusesToTruncateTheLog() {
        // TRUNCATE skips row triggers; the statement trigger and the permission cover it (AUD-02).
        savedLog("AuditTestTruncate");

        assertRefused(() -> jdbc.execute("truncate scea.audit_log"));
    }

    @Test
    void applicationUserHasNoPermissionToChangeTheLog() {
        // A superuser passes every permission check (the triggers still stop it): the check is about the
        // dedicated user of the back-end (GES-04), the one in docker/postgres/init.
        Boolean superuser = jdbc.queryForObject("select rolsuper from pg_roles where rolname = current_user",
                Boolean.class);
        assumeFalse(Boolean.TRUE.equals(superuser), "the database user of this run is a superuser");

        for (String privilege : List.of("UPDATE", "DELETE", "TRUNCATE")) {
            assertThat(jdbc.queryForObject("select has_table_privilege(current_user, 'scea.audit_log', ?)",
                    Boolean.class, privilege)).as(privilege).isFalse();
        }
        assertThat(jdbc.queryForObject("select has_table_privilege(current_user, 'scea.audit_log', 'INSERT')",
                Boolean.class)).isTrue();
    }

    @Test
    void bothTriggersExistAndAreEnabled() {
        // The application user is refused by the permission before any trigger runs, so the tests above
        // would stay green without the triggers. They are the layer that stops whoever has the
        // permission (e.g. a superuser), so the catalog is checked: 'O' means enabled.
        List<String> triggers = jdbc.queryForList("""
                select tgname from pg_trigger
                where tgrelid = 'scea.audit_log'::regclass and not tgisinternal and tgenabled = 'O'
                """, String.class);

        assertThat(triggers).contains("tg_audit_log_immutable", "tg_audit_log_no_truncate");
    }

    private void savedLog(String entityType) {
        publishAndLoad(new AuditEvent(null, Instant.parse("2026-10-10T12:00:02Z"), OperationType.CREATE,
                entityType, UUID.randomUUID(), null, Map.of("name", "x")));
    }

    /**
     * Refused by the permission of the application user (SQLSTATE 42501, "permissão negada") or, for a
     * user that has it, by the trigger (P0001, "somente de inclusão"). Checked by SQLSTATE, since
     * the text of the message depends on the language of the PostgreSQL installation.
     */
    private static void assertRefused(Runnable statement) {
        assertThatThrownBy(statement::run)
                .satisfies(error -> assertThat(sqlState(error)).isIn("42501", "P0001"));
    }

    private static String sqlState(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getSQLState() != null) {
                return sql.getSQLState();
            }
        }
        return null;
    }
}
