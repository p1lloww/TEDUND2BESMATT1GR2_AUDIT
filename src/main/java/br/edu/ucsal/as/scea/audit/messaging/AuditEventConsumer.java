package br.edu.ucsal.as.scea.audit.messaging;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Records every audit event published by the services (AUD-02, RF021, D08, D48): the {@code AuditLogRecorder} of
 * the monolith, now listening to the queue {@code audit.events} instead of the events of the same process.
 *
 * <ul>
 *   <li>The outbox of the services delivers at least once: an event already recorded (same {@code eventId}) is
 *       acknowledged and skipped, so no log is duplicated.</li>
 *   <li>Values whose key looks sensitive are dropped, as in the monolith: no password, hash or token in the log.</li>
 *   <li>A message that can never become a log goes to the dead letter queue instead of blocking the queue.</li>
 * </ul>
 */
@Component
class AuditEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(AuditEventConsumer.class);

    /** A key containing any of these parts, ignoring case, is dropped (e.g. {@code passwordHash}). */
    private static final Set<String> SENSITIVE_KEY_PARTS = Set.of("password", "passwd", "secret", "hash", "token");

    private final AuditLogRepository logs;

    AuditEventConsumer(AuditLogRepository logs) {
        this.logs = logs;
    }

    @RabbitListener(queues = AuditMessagingConfig.QUEUE)
    void on(AuditEventMessage event) {
        event.requireComplete();
        if (logs.existsById(event.eventId())) {
            log.info("Audit event {} from {} already recorded: repeated delivery skipped", event.eventId(), event.source());
            return;
        }
        try {
            logs.save(AuditLog.record(event.eventId(), event.userId(), event.occurredAt(), event.operationType(),
                    event.entityType(), event.entityId(), withoutSensitive(event.oldValues()),
                    withoutSensitive(event.newValues())));
            log.info("Audit event {} recorded: {} {} by {} ({})", event.eventId(), event.operationType(),
                    event.entityType(), event.userId(), event.source());
        } catch (DataIntegrityViolationException sameEventAtTheSameTime) {
            // Two deliveries of the same event at once: the primary key kept only one.
            log.info("Audit event {} recorded by a concurrent delivery", event.eventId());
        }
    }

    static Map<String, String> withoutSensitive(Map<String, String> values) {
        if (values == null) {
            return Map.of();
        }
        return values.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null && !isSensitive(entry.getKey()))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static boolean isSensitive(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return SENSITIVE_KEY_PARTS.stream().anyMatch(lower::contains);
    }
}
