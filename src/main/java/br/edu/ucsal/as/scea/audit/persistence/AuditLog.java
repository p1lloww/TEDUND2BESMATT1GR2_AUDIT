package br.edu.ucsal.as.scea.audit.persistence;

import br.edu.ucsal.as.scea.shared.audit.OperationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One line of the audit log: who did what, when, to which entity, and what changed (RF021, D08).
 *
 * <p>Insert-only (AUD-02, D08, RNF016), in three layers: the entity has no setters and is
 * {@link Immutable}, so Hibernate never writes an UPDATE for it; {@link AuditLogRepository} offers no
 * delete; and the database refuses UPDATE, DELETE and TRUNCATE, by permission of the application
 * user and by triggers. The account and the entity are only ids,
 * without foreign keys, so the log outlives any registration (D16). The column
 * {@code actor_login} is not filled yet: the event carries only the account id.
 *
 * <p>The id is the id of the event published by the service (AUD-02): a repeated delivery of the same event
 * hits the primary key instead of creating a second log. {@link Persistable} makes Spring Data always
 * INSERT it, never the UPDATE of a merge, which the table refuses.
 */
@Entity
@Immutable
@Table(name = "audit_log")
public class AuditLog implements Persistable<UUID> {

    @Id
    private UUID id;

    /** A log is only ever new: once saved or loaded it is never written again. */
    @Transient
    private boolean isNew = true;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor_account_id", updatable = false)
    private UUID actorAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, updatable = false, length = 20)
    private OperationType operationType;

    @Column(name = "entity_type", nullable = false, updatable = false, length = 100)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private UUID entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "previous_values", updatable = false, columnDefinition = "jsonb")
    private Map<String, String> previousValues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_values", updatable = false, columnDefinition = "jsonb")
    private Map<String, String> newValues;

    protected AuditLog() {
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markSaved() {
        isNew = false;
    }

    public static AuditLog record(UUID eventId, UUID actorAccountId, Instant occurredAt, OperationType operationType,
                                  String entityType, UUID entityId,
                                  Map<String, String> previousValues, Map<String, String> newValues) {
        AuditLog log = new AuditLog();
        log.id = Objects.requireNonNull(eventId, "eventId");
        log.actorAccountId = actorAccountId;
        log.occurredAt = occurredAt;
        log.operationType = operationType;
        log.entityType = entityType;
        log.entityId = entityId;
        log.previousValues = Map.copyOf(previousValues);
        log.newValues = Map.copyOf(newValues);
        return log;
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getActorAccountId() {
        return actorAccountId;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public Map<String, String> getPreviousValues() {
        return previousValues;
    }

    public Map<String, String> getNewValues() {
        return newValues;
    }
}
