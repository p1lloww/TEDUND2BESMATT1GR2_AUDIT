package br.edu.ucsal.as.scea.audit.controller;

import br.edu.ucsal.as.scea.audit.service.AuditLogQueryService;
import br.edu.ucsal.as.scea.audit.service.dto.AuditLogResponse;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the audit log query (AUD-03, RF022): filters, paging, validation, error format and the
 * Administrador profile (IDA-03). The service is a mock; the filters are tested against the database in
 * {@code AuditLogQueryIntegrationTest}.
 */
@WebMvcTest(AuditLogController.class)
@Import(WebSecurityTestConfig.class)
class AuditLogControllerTest {

    private static final UUID LOG_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");
    private static final UUID PROFESSOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuditLogQueryService service;

    @Test
    void searchPassesTheFourFiltersAndAnswersThePage() throws Exception {
        when(service.search(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 11), ACCOUNT_ID, OperationType.UPDATE,
                "Professor", PROFESSOR_ID, 1, 10)).thenReturn(new PageResponse<>(List.of(log()), 1, 10, 11, 2));

        mvc.perform(get("/audit-logs").with(account("ADMIN"))
                        .param("from", "2026-10-01").param("to", "2026-10-11")
                        .param("accountId", ACCOUNT_ID.toString()).param("operationType", "UPDATE")
                        .param("entityType", "Professor").param("entityId", PROFESSOR_ID.toString())
                        .param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(LOG_ID.toString()))
                .andExpect(jsonPath("$.content[0].occurredAt").value("2026-10-11T10:30:00-03:00"))
                .andExpect(jsonPath("$.content[0].actorAccountId").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.content[0].operationType").value("UPDATE"))
                .andExpect(jsonPath("$.content[0].entityType").value("Professor"))
                .andExpect(jsonPath("$.content[0].previousValues.phone").value("71999990000"))
                .andExpect(jsonPath("$.content[0].newValues.phone").value("71988880000"))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void searchWithoutFiltersAsksForTheFirstPageOfTwenty() throws Exception {
        when(service.search(null, null, null, null, null, null, 0, 20)).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/audit-logs").with(account("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void invalidParametersReturn400() throws Exception {
        String[][] invalid = {{"from", "11/10/2026"}, {"accountId", "x"}, {"operationType", "DELETE"},
                {"size", "101"}, {"page", "-1"}};
        for (String[] parameter : invalid) {
            mvc.perform(get("/audit-logs").with(account("ADMIN")).param(parameter[0], parameter[1]))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void periodEndingBeforeItStartsReturns422() throws Exception {
        when(service.search(any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenThrow(new BusinessRuleException("to", "A data final não pode ser anterior à data inicial."));

        mvc.perform(get("/audit-logs").with(account("ADMIN")).param("from", "2026-10-11").param("to", "2026-10-10"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("A data final não pode ser anterior à data inicial."));
    }

    @Test
    void entityTypesListsTheOptionsOfTheFilter() throws Exception {
        when(service.entityTypes()).thenReturn(List.of("Professor", "Space"));

        mvc.perform(get("/audit-logs/entity-types").with(account("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("Professor"))
                .andExpect(jsonPath("$[1]").value("Space"));
    }

    @Test
    void onlyTheAdministratorReadsTheLogs() throws Exception {
        for (String profile : new String[] {"COLLABORATOR", "USER"}) {
            mvc.perform(get("/audit-logs").with(account("USER", profile)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Acesso negado"));
            mvc.perform(get("/audit-logs/entity-types").with(account(profile))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/audit-logs")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void thereIsNoRouteToChangeOrDeleteALog() throws Exception {
        // AUD-02: not even the administrator changes a log.
        mvc.perform(put("/audit-logs/{id}", LOG_ID).with(account("ADMIN"))).andExpect(status().is4xxClientError());
        mvc.perform(delete("/audit-logs/{id}", LOG_ID).with(account("ADMIN"))).andExpect(status().is4xxClientError());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- helpers

    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }

    private static AuditLogResponse log() {
        return new AuditLogResponse(LOG_ID, OffsetDateTime.parse("2026-10-11T10:30:00-03:00"), ACCOUNT_ID,
                OperationType.UPDATE, "Professor", PROFESSOR_ID, Map.of("phone", "71999990000"),
                Map.of("phone", "71988880000"));
    }
}
