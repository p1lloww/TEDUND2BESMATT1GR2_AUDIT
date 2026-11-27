package br.edu.ucsal.as.scea.audit.service.dto;

import br.edu.ucsal.as.scea.shared.audit.OperationType;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * One line of the audit log as the administrator sees it (RF021, RF022, AUD-03). Passwords and hashes
 * never reach the log (RNF009), so nothing is hidden here.
 *
 * @param occurredAt     date and time of the operation, in the time zone of the institution
 * @param actorAccountId account that did the operation; empty on a login attempt with an unknown e-mail
 * @param entityType     name of the affected entity, e.g. {@code Professor}
 * @param previousValues values before the operation (empty on a creation)
 * @param newValues      values after the operation
 */
public record AuditLogResponse(
        UUID id,
        OffsetDateTime occurredAt,
        UUID actorAccountId,
        OperationType operationType,
        String entityType,
        UUID entityId,
        Map<String, String> previousValues,
        Map<String, String> newValues) {
}
