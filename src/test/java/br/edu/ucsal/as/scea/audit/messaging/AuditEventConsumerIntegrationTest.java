package br.edu.ucsal.as.scea.audit.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.ucsal.as.scea.TestcontainersConfiguration;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The consumer end to end (AUD-02) with a real RabbitMQ and PostgreSQL: a message published on the exchange
 * {@code scea.audit}, as the outbox of a service will publish it, becomes one line of {@code audit_log}.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AuditEventConsumerIntegrationTest {

    private static final Duration WAIT = Duration.ofSeconds(10);

    @Autowired
    private RabbitTemplate rabbit;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void publishedEventBecomesOneLogWithItsValues() {
        UUID eventId = UUID.randomUUID();
        UUID professor = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        publish("academic.Professor", """
                {"eventId":"%s","source":"academic-service","userId":"%s","occurredAt":"2026-11-27T12:00:00Z",
                 "operationType":"CREATE","entityType":"Professor","entityId":"%s",
                 "oldValues":{},"newValues":{"fullName":"Ana Souza","email":"ana@ucsal.br"}}"""
                .formatted(eventId, admin, professor));

        await().atMost(WAIT).until(() -> count(eventId) == 1);
        Map<String, Object> row = jdbc.queryForMap("""
                select actor_account_id, operation_type, entity_type, entity_id, new_values::text as new_values, occurred_at
                from scea.audit_log where id = ?""", eventId);
        assertThat(row.get("actor_account_id")).isEqualTo(admin);
        assertThat(row.get("operation_type")).isEqualTo("CREATE");
        assertThat(row.get("entity_type")).isEqualTo("Professor");
        assertThat(row.get("entity_id")).isEqualTo(professor);
        assertThat((String) row.get("new_values")).contains("\"fullName\": \"Ana Souza\"");
    }

    /** The outbox delivers at least once: the same event twice is still one log. */
    @Test
    void repeatedEventIsRecordedOnce() throws Exception {
        UUID eventId = UUID.randomUUID();
        String event = """
                {"eventId":"%s","source":"identity-service","userId":null,"occurredAt":"2026-11-27T12:00:00Z",
                 "operationType":"AUTHENTICATION","entityType":"UserAccount","entityId":null,
                 "oldValues":{},"newValues":{"result":"FAILURE"}}""".formatted(eventId);

        publish("identity.UserAccount", event);
        await().atMost(WAIT).until(() -> count(eventId) == 1);
        publish("identity.UserAccount", event);
        UUID marker = UUID.randomUUID();
        publish("identity.UserAccount", event.replace(eventId.toString(), marker.toString()));
        // The marker is processed after the repeated one: when it is recorded, the repetition was already handled.
        await().atMost(WAIT).until(() -> count(marker) == 1);

        assertThat(count(eventId)).isEqualTo(1);
    }

    /** As the AuditLogRecorder of the monolith: no password, hash or token in the log. */
    @Test
    void sensitiveValuesAreDropped() {
        UUID eventId = UUID.randomUUID();

        publish("identity.UserAccount", """
                {"eventId":"%s","source":"identity-service","userId":null,"occurredAt":"2026-11-27T12:00:00Z",
                 "operationType":"UPDATE","entityType":"UserAccount","entityId":null,
                 "oldValues":{"passwordHash":"$2a$10$x"},"newValues":{"passwordHash":"$2a$10$y","resetToken":"abc","status":"ACTIVE"}}"""
                .formatted(eventId));

        await().atMost(WAIT).until(() -> count(eventId) == 1);
        String values = jdbc.queryForObject("select previous_values::text || new_values::text from scea.audit_log where id = ?",
                String.class, eventId);
        assertThat(values).contains("\"status\": \"ACTIVE\"").doesNotContain("passwordHash", "resetToken", "$2a$");
    }

    /** A message that can never become a log goes to the dead letter queue; the next one is recorded normally. */
    @Test
    void brokenMessagesGoToTheDeadLetterQueueAndTheQueueGoesOn() {
        int deadBefore = deadLetters();
        publish("academic.Professor", "{not json");
        publish("academic.Professor", """
                {"eventId":null,"source":"academic-service","occurredAt":"2026-11-27T12:00:00Z","operationType":"CREATE",
                 "entityType":"Professor"}""");
        UUID next = UUID.randomUUID();
        publish("academic.Professor", """
                {"eventId":"%s","source":"academic-service","userId":null,"occurredAt":"2026-11-27T12:00:00Z",
                 "operationType":"UPDATE","entityType":"Professor","entityId":null,"oldValues":{},"newValues":{}}"""
                .formatted(next));

        await().atMost(WAIT).until(() -> count(next) == 1);
        await().atMost(WAIT).until(() -> deadLetters() == deadBefore + 2);
    }

    private void publish(String routingKey, String json) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbit.send(AuditMessagingConfig.EXCHANGE, routingKey, new Message(json.getBytes(), properties));
    }

    private int count(UUID eventId) {
        return jdbc.queryForObject("select count(*) from scea.audit_log where id = ?", Integer.class, eventId);
    }

    private int deadLetters() {
        var info = rabbit.execute(channel -> channel.queueDeclarePassive(AuditMessagingConfig.DEAD_LETTERS));
        return info.getMessageCount();
    }
}
