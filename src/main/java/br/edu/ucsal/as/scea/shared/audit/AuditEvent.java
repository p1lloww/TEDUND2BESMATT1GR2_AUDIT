package br.edu.ucsal.as.scea.shared.audit;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Something that happened in a module and must be recorded in the audit log (RF021).
 *
 * <p>Modules publish it with Spring's {@code ApplicationEventPublisher}; the Audit module
 * listens to it and stores the log (D16, AUD-01). Publishers do not depend on the Audit module.
 *
 * <p>Passwords and password hashes must never be placed in {@code oldValues} or
 * {@code newValues} (D15, RNF009).
 *
 * @param userId account responsible for the operation; {@code null} only when no account can
 *     be identified, such as a login attempt with an unknown e-mail, or when the system acts by
 *     itself, such as sending the invitation e-mail after the commit (IDA-07)
 * @param occurredAt when the operation happened
 * @param operationType type of operation
 * @param entityType affected entity, by its class name in the code (e.g. {@code "Professor"})
 * @param entityId id of the affected entity (D21); {@code null} when there is none
 * @param oldValues field values before the operation; empty for a creation
 * @param newValues field values after the operation; empty when nothing changed
 */
public record AuditEvent(
        UUID userId,
        Instant occurredAt,
        OperationType operationType,
        String entityType,
        UUID entityId,
        Map<String, String> oldValues,
        Map<String, String> newValues) {

    public AuditEvent {
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(operationType, "operationType");
        Objects.requireNonNull(entityType, "entityType");
        oldValues = oldValues == null ? Map.of() : Map.copyOf(oldValues);
        newValues = newValues == null ? Map.of() : Map.copyOf(newValues);
    }
}
