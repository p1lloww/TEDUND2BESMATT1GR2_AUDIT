package br.edu.ucsal.as.scea.audit.service;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogSpecifications;
import br.edu.ucsal.as.scea.audit.service.dto.AuditLogResponse;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Query of the audit log by the administrator, to monitor the system (RF022, AUD-03).
 *
 * <p>Read-only: the logs are written only by {@link AuditLogRecorder} and never changed (AUD-02, D08).
 * The period is given in days of the institution's time zone, both inclusive; the most recent logs
 * come first.
 */
@Service
public class AuditLogQueryService {

    static final String INVALID_PERIOD = "A data final não pode ser anterior à data inicial.";

    private final AuditLogRepository logs;
    private final ZoneId zone;

    public AuditLogQueryService(AuditLogRepository logs, Clock clock) {
        this.logs = logs;
        this.zone = clock.getZone();
    }

    /**
     * Page of logs with the given filters; each one left empty is ignored.
     *
     * @param from       first day of the period, inclusive
     * @param to         last day of the period, inclusive
     * @param accountId  account that did the operation (the user)
     * @param entityType name of the affected entity, e.g. {@code Professor}, ignoring case
     * @param entityId   one record of the entity, e.g. to see the whole history of a professor
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(LocalDate from, LocalDate to, UUID accountId,
                                                 OperationType operationType, String entityType, UUID entityId,
                                                 int page, int size) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new BusinessRuleException("to", INVALID_PERIOD);
        }
        Instant start = from == null ? null : from.atStartOfDay(zone).toInstant();
        // The whole last day: up to the start of the next one, exclusive.
        Instant end = to == null ? null : to.plusDays(1).atStartOfDay(zone).toInstant();
        String type = entityType == null || entityType.isBlank() ? null : entityType.strip();

        return PageResponse.of(
                logs.findAll(AuditLogSpecifications.filter(start, end, accountId, operationType, type, entityId),
                        mostRecentFirst(page, size)),
                this::response);
    }

    /** Names of the entities that already have logs, for the entity filter of the screen. */
    @Transactional(readOnly = true)
    public List<String> entityTypes() {
        return logs.findEntityTypes();
    }

    /** The id breaks ties between logs of the same instant, so no line repeats or skips between pages. */
    private static Pageable mostRecentFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
    }

    private AuditLogResponse response(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getOccurredAt().atZone(zone).toOffsetDateTime(),
                log.getActorAccountId(), log.getOperationType(), log.getEntityType(), log.getEntityId(),
                log.getPreviousValues(), log.getNewValues());
    }
}
