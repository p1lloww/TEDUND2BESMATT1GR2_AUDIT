package br.edu.ucsal.as.scea.shared.web.error;

import br.edu.ucsal.as.scea.shared.exception.BusinessException;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.exception.UnauthenticatedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Turns every exception thrown by a controller into an {@link ApiError} (GES-06, RNF003).
 *
 * <p>Messages are in Portuguese and field errors use the (field, message) format. No internal
 * detail (stack trace, SQL, class names) is sent to the client; unexpected errors are logged.
 *
 * <p>Services report refusals with {@link BusinessRuleException} (422), {@link ConflictException}
 * (409), {@link ResourceNotFoundException} (404) or {@link UnauthenticatedException} (401).
 * Controllers do not catch them.
 *
 * <p>Only exceptions raised inside Spring MVC get here. A request refused by the Spring Security
 * filters (e.g. invalid token) never reaches a controller: {@code shared.security.ApiErrorSecurityHandler}
 * writes the same {@link ApiError} for those.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String INVALID_FIELDS = "Há campos inválidos na requisição.";
    static final String INVALID_BODY = "O corpo da requisição está ausente ou não é um JSON válido.";
    static final String UNKNOWN_FIELDS = "O corpo da requisição contém campos não reconhecidos.";
    static final String INTERNAL_ERROR = "Ocorreu um erro interno no servidor. Tente novamente mais tarde.";
    public static final String UNAUTHENTICATED = "Autenticação necessária. Faça login novamente.";
    public static final String ACCESS_DENIED = "Você não tem permissão para esta operação.";

    private static final Comparator<String> NULLS_FIRST = Comparator.nullsFirst(Comparator.naturalOrder());

    // ---------------------------------------------------------------- 400: invalid input

    /** Bean Validation on a {@code @Valid @RequestBody} DTO. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidBody(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<FieldMessage> fields = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            String message = error.isBindingFailure() ? "Valor em formato inválido." : error.getDefaultMessage();
            fields.add(new FieldMessage(error.getField(), message));
        }
        ex.getBindingResult().getGlobalErrors()
                .forEach(error -> fields.add(new FieldMessage(null, error.getDefaultMessage())));
        return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request, fields);
    }

    /** Constraints on controller parameters, e.g. {@code @RequestParam @Size(max = 50) String name}. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidParameters(HandlerMethodValidationException ex, HttpServletRequest request) {
        List<FieldMessage> fields = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            String parameter = result.getMethodParameter().getParameterName();
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                String field = error instanceof FieldError fieldError ? fieldError.getField() : parameter;
                fields.add(new FieldMessage(field, error.getDefaultMessage()));
            }
        }
        return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request, fields);
    }

    /** Validation triggered outside the controller, e.g. a service annotated with {@code @Validated}. */
    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleConstraintViolations(ConstraintViolationException ex, HttpServletRequest request) {
        List<FieldMessage> fields = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            fields.add(new FieldMessage(lastNode(violation.getPropertyPath()), violation.getMessage()));
        }
        return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request, fields);
    }

    /** Malformed JSON, unknown field, or a value of the wrong type (e.g. text where a number is expected). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest request) {
        Throwable cause = ex.getCause();
        if (cause instanceof UnrecognizedPropertyException unknown) {
            return error(HttpStatus.BAD_REQUEST, UNKNOWN_FIELDS, request,
                    List.of(new FieldMessage(jsonPath(unknown), "Campo não reconhecido.")));
        }
        if (cause instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request,
                    List.of(new FieldMessage(jsonPath(mismatch), "Valor em formato inválido.")));
        }
        return error(HttpStatus.BAD_REQUEST, INVALID_BODY, request, List.of());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request,
                List.of(new FieldMessage(ex.getParameterName(), "Parâmetro obrigatório.")));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleParameterTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, INVALID_FIELDS, request,
                List.of(new FieldMessage(ex.getName(), "Valor em formato inválido.")));
    }

    // ---------------------------------------------------------------- business exceptions

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return businessError(HttpStatus.NOT_FOUND, ex, request);
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleConflict(ConflictException ex, HttpServletRequest request) {
        return businessError(HttpStatus.CONFLICT, ex, request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    public ApiError handleBusinessRule(BusinessRuleException ex, HttpServletRequest request) {
        return businessError(HttpStatus.UNPROCESSABLE_CONTENT, ex, request);
    }

    @ExceptionHandler(UnauthenticatedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiError handleUnauthenticated(UnauthenticatedException ex, HttpServletRequest request) {
        return businessError(HttpStatus.UNAUTHORIZED, ex, request);
    }

    // ---------------------------------------------------------------- Spring Security inside MVC

    /** Authentication required by a check inside MVC, e.g. method security without a token (IDA-03). */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiError handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, UNAUTHENTICATED, request, List.of());
    }

    /** Authenticated, but the profile does not allow it, e.g. {@code @PreAuthorize} (IDA-03, RNF010). */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, ACCESS_DENIED, request, List.of());
    }

    /**
     * A database constraint (unique, FK, check) refused the operation (RNF026). Services check the
     * rules first; this covers what slips through, such as two simultaneous registrations.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return error(HttpStatus.CONFLICT,
                "A operação viola uma restrição dos dados (registro duplicado ou vínculo inválido).", request, List.of());
    }

    // ---------------------------------------------------------------- HTTP protocol errors

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleUnknownPath(NoResourceFoundException ex, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "Endereço não encontrado.", request, List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public ApiError handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return error(HttpStatus.METHOD_NOT_ALLOWED,
                "O método " + ex.getMethod() + " não é permitido neste endereço.", request, List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ApiError handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Tipo de conteúdo não suportado. Envie os dados como application/json.", request, List.of());
    }

    // ---------------------------------------------------------------- anything else

    /**
     * Last resort. Spring exceptions that already carry a 4xx status (e.g. {@code ResponseStatusException})
     * keep it; everything else becomes a 500 with no details for the client and a full log on the server.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse withStatus) {
            HttpStatus status = HttpStatus.resolve(withStatus.getStatusCode().value());
            if (status != null && status.is4xxClientError()) {
                return ResponseEntity.status(status)
                        .body(error(status, "Não foi possível processar a requisição.", request, List.of()));
            }
        }
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(error(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR, request, List.of()));
    }

    // ---------------------------------------------------------------- helpers

    private ApiError businessError(HttpStatus status, BusinessException ex, HttpServletRequest request) {
        List<FieldMessage> fields = ex.getField() == null
                ? List.of()
                : List.of(new FieldMessage(ex.getField(), ex.getMessage()));
        return error(status, ex.getMessage(), request, fields);
    }

    /** Also used by the Spring Security handlers, so errors from the filters have the same format. */
    public static ApiError error(HttpStatus status, String message, HttpServletRequest request, List<FieldMessage> fields) {
        List<FieldMessage> sorted = fields.stream()
                .sorted(Comparator.comparing(FieldMessage::field, NULLS_FIRST)
                        .thenComparing(FieldMessage::message, NULLS_FIRST))
                .toList();
        return new ApiError(status.value(), description(status), message, request.getRequestURI(),
                OffsetDateTime.now(), sorted);
    }

    static String description(HttpStatus status) {
        return switch (status.value()) {
            case 400 -> "Requisição inválida";
            case 401 -> "Não autenticado";
            case 403 -> "Acesso negado";
            case 404 -> "Não encontrado";
            case 405 -> "Método não permitido";
            case 409 -> "Conflito";
            case 415 -> "Tipo de conteúdo não suportado";
            case 422 -> "Regra de negócio violada";
            case 500 -> "Erro interno";
            default -> status.getReasonPhrase();
        };
    }

    /** Builds the field path in the JSON, e.g. {@code proRectorates[0].name}. */
    private static String jsonPath(JacksonException ex) {
        return ex.getPath().stream()
                .map(ref -> ref.getPropertyName() != null ? "." + ref.getPropertyName() : "[" + ref.getIndex() + "]")
                .collect(Collectors.joining())
                .replaceFirst("^\\.", "");
    }

    private static String lastNode(Path path) {
        String name = null;
        for (Path.Node node : path) {
            name = node.getName();
        }
        return name;
    }
}
