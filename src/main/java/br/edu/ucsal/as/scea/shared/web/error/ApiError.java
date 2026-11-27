package br.edu.ucsal.as.scea.shared.web.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Body of every error response of the API (GES-06, RNF003).
 *
 * <pre>
 * {
 *   "status": 400,
 *   "error": "Requisição inválida",
 *   "message": "Há campos inválidos na requisição.",
 *   "path": "/institutions",
 *   "timestamp": "2026-10-05T17:30:00-03:00",
 *   "fields": [ { "field": "acronym", "message": "Campo obrigatório." } ]
 * }
 * </pre>
 *
 * @param status HTTP status code
 * @param error short description of the status, in Portuguese
 * @param message message for the user, in Portuguese
 * @param path request path
 * @param timestamp when the error happened
 * @param fields field errors; omitted from the JSON when empty
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@Schema(description = "Formato padrão das respostas de erro")
public record ApiError(
        @Schema(example = "400") int status,
        @Schema(example = "Requisição inválida") String error,
        @Schema(example = "Há campos inválidos na requisição.") String message,
        @Schema(example = "/institutions") String path,
        OffsetDateTime timestamp,
        List<FieldMessage> fields) {

    public ApiError {
        fields = fields == null ? List.of() : List.copyOf(fields);
    }
}
