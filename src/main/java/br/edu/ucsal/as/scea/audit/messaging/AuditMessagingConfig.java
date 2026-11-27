package br.edu.ucsal.as.scea.audit.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The RabbitMQ side of the audit (AUD-02, D48), declared by the audit-service when it starts:
 *
 * <pre>
 * services ──publish "&lt;service&gt;.&lt;Entity&gt;"──▶ exchange scea.audit (topic, durable)
 *                                               └─ binding "#" ──▶ queue audit.events (durable) ──▶ AuditEventConsumer
 *                                                                    └─ rejected ──▶ audit.events.dlq (kept for analysis)
 * </pre>
 *
 * <p>The routing key carries the service and the entity (e.g. {@code identity.UserAccount}): the queue takes all of
 * them today, and another queue could take only part of them later without changing the publishers.
 */
@Configuration
class AuditMessagingConfig {

    static final String EXCHANGE = "scea.audit";
    static final String QUEUE = "audit.events";
    static final String DEAD_LETTERS = "audit.events.dlq";

    @Bean
    Declarables auditTopology() {
        TopicExchange exchange = ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
        Queue deadLetters = QueueBuilder.durable(DEAD_LETTERS).build();
        Queue events = QueueBuilder.durable(QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(DEAD_LETTERS)
                .build();
        Binding all = BindingBuilder.bind(events).to(exchange).with("#");
        return new Declarables(exchange, events, deadLetters, all);
    }

    /** The messages are JSON (Jackson 3: dates in ISO-8601, unknown fields ignored). */
    @Bean
    MessageConverter auditMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
