package br.edu.ucsal.as.scea.audit.messaging;

import br.edu.ucsal.as.scea.shared.audit.OperationType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * The audit event as the services publish it on the exchange {@code scea.audit} (AUD-02, D48): the fields of the
 * {@code AuditEvent} of the monolith, plus the id of the event (the outbox gives it, and it becomes the id of the
 * log) and the service that published it. The contract is in the README.
 *
 * @param eventId unique id of the event; the same event delivered twice is recorded once
 * @param source the service that published it, e.g. {@code academic-service}
 * @param userId account that did the operation; {@code null} on a failed login without account
 * @param occurredAt when the operation happened, in the service
 * @param operationType CREATE, UPDATE, DEACTIVATE, APPROVE, REJECT or AUTHENTICATION (RF021)
 * @param entityType the entity, e.g. {@code Professor}
 * @param entityId the entity id, when there is one
 * @param oldValues the values before; empty on a creation
 * @param newValues the values after
 */
public record AuditEventMessage(UUID eventId, String source, UUID userId, Instant occurredAt, OperationType operationType,
                                String entityType, UUID entityId, Map<String, String> oldValues,
                                Map<String, String> newValues) {

    /** What a log cannot do without; a message missing it goes to the dead letter queue. */
    void requireComplete() {
        if (eventId == null || occurredAt == null || operationType == null || entityType == null || entityType.isBlank()) {
            throw new InvalidAuditEventException("Incomplete audit event " + eventId + " from " + source
                    + ": eventId, occurredAt, operationType and entityType are required");
        }
    }
}
