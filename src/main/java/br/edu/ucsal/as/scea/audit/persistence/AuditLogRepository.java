package br.edu.ucsal.as.scea.audit.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage of the audit log (RF021): insert and read only (AUD-02, D08, RNF016).
 *
 * <p>Extends Spring Data's bare {@link Repository} instead of {@code JpaRepository} on purpose: only
 * the methods declared here exist, so there is no {@code delete}, {@code deleteAll} or
 * {@code saveAll} to call by mistake. The database refuses changes anyway (permission and
 * triggers); this keeps the code from trying. New queries are added here as reads only.
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    /** Inserts a new log. A log already saved is never changed ({@code AuditLog} is immutable). */
    AuditLog save(AuditLog log);

    Optional<AuditLog> findById(UUID id);

    /** Whether the event was already recorded: a delivery repeated by the outbox (AUD-02). */
    boolean existsById(UUID id);

    List<AuditLog> findAll();

    /**
     * Page of logs matching the filters of the audit screen (RF022, AUD-03). Declared here with the same
     * signature as in {@code JpaSpecificationExecutor}, so Spring Data runs it, without exposing that
     * interface's {@code delete(Specification)}.
     */
    Page<AuditLog> findAll(Specification<AuditLog> filter, Pageable pageable);

    /** Names of the entities that already have logs, in alphabetical order: options of the entity filter. */
    @Query("select distinct l.entityType from AuditLog l order by l.entityType")
    List<String> findEntityTypes();
}
