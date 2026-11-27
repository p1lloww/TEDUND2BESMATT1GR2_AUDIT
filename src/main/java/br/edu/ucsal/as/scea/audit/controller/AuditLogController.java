package br.edu.ucsal.as.scea.audit.controller;

import br.edu.ucsal.as.scea.audit.service.AuditLogQueryService;
import br.edu.ucsal.as.scea.audit.service.dto.AuditLogResponse;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Query of the audit log (AUD-03, RF022). Administrator only (IDA-03).
 *
 * <p>The dates are ISO-8601 only ({@code 2026-10-11}, PADRAO_API): without {@code @DateTimeFormat},
 * Spring would also accept the short format of the server's language ({@code 11/10/2026} in pt-BR,
 * read as month/day in en-US), and the same request would mean different days on different machines.
 *
 * <p>Read-only on purpose: there is no route to change or delete a log (AUD-02, D08, RNF016), and
 * {@code AuditLogImmutabilityTest} breaks the build if one appears in this module.
 */
@RestController
@PreAuthorize(AccessProfiles.ADMIN)
@RequestMapping("/audit-logs")
@Tag(name = "Auditoria", description = "Consulta dos logs de auditoria pelo administrador (RF022)")
public class AuditLogController {

    private final AuditLogQueryService service;

    public AuditLogController(AuditLogQueryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista os logs, paginada, do mais recente para o mais antigo, com filtros opcionais por "
            + "período (datas inclusivas), usuário (conta), tipo de operação e entidade (RF022)")
    public PageResponse<AuditLogResponse> search(
            @Parameter(description = "Primeiro dia do período (aaaa-mm-dd), inclusive")
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @Parameter(description = "Último dia do período (aaaa-mm-dd), inclusive")
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @Parameter(description = "Conta que fez a operação")
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) OperationType operationType,
            @Parameter(description = "Entidade afetada, ex.: Professor (lista em /audit-logs/entity-types)")
            @RequestParam(required = false) @Size(max = 100) String entityType,
            @Parameter(description = "Registro da entidade, para ver todo o histórico dele")
            @RequestParam(required = false) UUID entityId,
            @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) int page,
            @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return service.search(from, to, accountId, operationType, entityType, entityId, page, size);
    }

    @GetMapping("/entity-types")
    @Operation(summary = "Nomes das entidades que já têm logs, em ordem alfabética: opções do filtro de entidade")
    public List<String> entityTypes() {
        return service.entityTypes();
    }
}
