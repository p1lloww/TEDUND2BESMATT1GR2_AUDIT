package br.edu.ucsal.as.scea.audit.persistence;

import br.edu.ucsal.as.scea.shared.audit.OperationType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Filters of the audit log query (RF022, AUD-03): each filter left empty is ignored, and the ones
 * given add up (AND). Criteria query: every value goes as a bound parameter (RNF015).
 */
public final class AuditLogSpecifications {

    private AuditLogSpecifications() {
    }

    /**
     * @param from      start of the period, inclusive
     * @param until     end of the period, exclusive
     * @param accountId account that did the operation (the user)
     * @param entityType name of the affected entity, e.g. {@code Professor}, ignoring case
     * @param entityId  one record of the entity
     */
    public static Specification<AuditLog> filter(Instant from, Instant until, UUID accountId,
                                                 OperationType operationType, String entityType, UUID entityId) {
        return (root, query, builder) -> {
            List<Predicate> filters = new ArrayList<>();
            if (from != null) {
                filters.add(builder.greaterThanOrEqualTo(root.get("occurredAt"), from));
            }
            if (until != null) {
                filters.add(builder.lessThan(root.get("occurredAt"), until));
            }
            if (accountId != null) {
                filters.add(builder.equal(root.get("actorAccountId"), accountId));
            }
            if (operationType != null) {
                filters.add(builder.equal(root.get("operationType"), operationType));
            }
            if (entityType != null) {
                filters.add(builder.equal(builder.lower(root.get("entityType")), entityType.toLowerCase(Locale.ROOT)));
            }
            if (entityId != null) {
                filters.add(builder.equal(root.get("entityId"), entityId));
            }
            return builder.and(filters.toArray(Predicate[]::new));
        };
    }
}
