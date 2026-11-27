package br.edu.ucsal.as.scea.audit.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ucsal.as.scea.shared.audit.OperationType;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The rules of the consumer that need no broker (AUD-02): the sensitive keys and the required fields. */
class AuditEventConsumerTest {

    @Test
    void sensitiveKeysAreDroppedIgnoringCase() {
        Map<String, String> values = new HashMap<>(Map.of("passwordHash", "x", "NewPassword", "y", "apiSecret", "z",
                "resetToken", "t", "PASSWD", "p", "fullName", "Ana"));
        values.put("nullValue", null);

        assertThat(AuditEventConsumer.withoutSensitive(values)).containsExactly(Map.entry("fullName", "Ana"));
        assertThat(AuditEventConsumer.withoutSensitive(null)).isEmpty();
    }

    @Test
    void eventWithoutItsRequiredFieldsIsInvalid() {
        AuditEventMessage noId = new AuditEventMessage(null, "academic-service", null, Instant.now(), OperationType.CREATE,
                "Professor", null, Map.of(), Map.of());
        AuditEventMessage noType = new AuditEventMessage(UUID.randomUUID(), "academic-service", null, Instant.now(), null,
                "Professor", null, Map.of(), Map.of());

        assertThatThrownBy(noId::requireComplete).isInstanceOf(InvalidAuditEventException.class);
        assertThatThrownBy(noType::requireComplete).isInstanceOf(InvalidAuditEventException.class);
    }
}
