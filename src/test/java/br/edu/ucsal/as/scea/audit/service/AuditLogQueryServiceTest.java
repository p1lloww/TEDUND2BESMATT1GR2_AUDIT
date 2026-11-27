package br.edu.ucsal.as.scea.audit.service;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import br.edu.ucsal.as.scea.audit.service.dto.AuditLogResponse;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Audit log query (AUD-03, RF022) with the repository replaced by a mock. The filters themselves run
 * against the real PostgreSQL in {@code AuditLogQueryIntegrationTest}.
 */
class AuditLogQueryServiceTest {

    private static final ZoneId BAHIA = ZoneId.of("America/Bahia");

    private AuditLogRepository logs;
    private AuditLogQueryService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        logs = mock(AuditLogRepository.class);
        service = new AuditLogQueryService(logs, Clock.fixed(Instant.parse("2026-10-11T15:00:00Z"), BAHIA));
        when(logs.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(), call.getArgument(1), 0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void mostRecentFirstWithTheIdBreakingTies() {
        service.search(null, null, null, null, null, null, 2, 50);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(logs).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue()).isEqualTo(
                PageRequest.of(2, 50, Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"))));
    }

    @Test
    void endBeforeStartIsRefused() {
        assertThatThrownBy(() -> service.search(LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 10),
                null, null, null, null, 0, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(AuditLogQueryService.INVALID_PERIOD)
                .extracting("field").isEqualTo("to");
        verifyNoInteractions(logs);
    }

    @Test
    void aOneDayPeriodIsAccepted() {
        LocalDate day = LocalDate.of(2026, 10, 11);

        assertThat(service.search(day, day, null, null, null, null, 0, 20).totalElements()).isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void answersEachLogWithTheTimeInTheZoneOfTheInstitution() {
        UUID account = UUID.randomUUID();
        UUID professor = UUID.randomUUID();
        AuditLog log = AuditLog.record(UUID.randomUUID(), account, Instant.parse("2026-10-11T13:30:00Z"), OperationType.UPDATE,
                "Professor", professor, Map.of("phone", "71999990000"), Map.of("phone", "71988880000"));
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(log, "id", id);
        when(logs.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(log), call.getArgument(1), 1));

        PageResponse<AuditLogResponse> page = service.search(null, null, null, null, null, null, 0, 20);

        assertThat(page.content()).containsExactly(new AuditLogResponse(id,
                OffsetDateTime.parse("2026-10-11T10:30:00-03:00"), account, OperationType.UPDATE, "Professor",
                professor, Map.of("phone", "71999990000"), Map.of("phone", "71988880000")));
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void entityTypesComeFromTheLogs() {
        when(logs.findEntityTypes()).thenReturn(List.of("Professor", "Space"));

        assertThat(service.entityTypes()).containsExactly("Professor", "Space");
    }
}
