package br.edu.ucsal.as.scea.shared.web.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Error tied to one field of the request, in the (field, message) format (GES-06).
 *
 * @param field field name as sent in the JSON or query parameter; {@code null} for a general error
 * @param message message in Portuguese to show next to the field (RNF003)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Erro de um campo da requisição")
public record FieldMessage(
        @Schema(example = "acronym") String field,
        @Schema(example = "Campo obrigatório.") String message) {
}
