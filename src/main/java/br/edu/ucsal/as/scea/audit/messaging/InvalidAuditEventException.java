package br.edu.ucsal.as.scea.audit.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;

/** A message that can never become a log: rejected without requeue, so it goes to the dead letter queue. */
class InvalidAuditEventException extends AmqpRejectAndDontRequeueException {

    InvalidAuditEventException(String message) {
        super(message);
    }
}
