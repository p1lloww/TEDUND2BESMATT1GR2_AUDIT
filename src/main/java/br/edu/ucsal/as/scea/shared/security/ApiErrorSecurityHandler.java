package br.edu.ucsal.as.scea.shared.security;

import br.edu.ucsal.as.scea.shared.web.error.ApiError;
import br.edu.ucsal.as.scea.shared.web.error.GlobalExceptionHandler;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Writes the {@link ApiError} for requests refused by the security filters (GES-06, RNF003).
 *
 * <p>Those requests never reach Spring MVC, so {@link GlobalExceptionHandler} does not see them;
 * without this class the answer would be an empty body. The Bearer defaults still run first and
 * set the status and the {@code WWW-Authenticate} header (RFC 6750); only the body is added.
 *
 * <ul>
 *   <li>401: token missing where required (IDA-03), malformed, forged or expired.</li>
 *   <li>403: valid token, but the profile does not allow the route (IDA-03, RNF010).</li>
 * </ul>
 */
public class ApiErrorSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final AuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    private final AccessDeniedHandler bearerAccessDenied = new BearerTokenAccessDeniedHandler();
    private final JsonMapper jsonMapper;

    public ApiErrorSecurityHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException, ServletException {
        bearerEntryPoint.commence(request, response, ex);
        write(response, GlobalExceptionHandler.error(HttpStatus.UNAUTHORIZED,
                GlobalExceptionHandler.UNAUTHENTICATED, request, List.of()));
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException, ServletException {
        bearerAccessDenied.handle(request, response, ex);
        write(response, GlobalExceptionHandler.error(HttpStatus.FORBIDDEN,
                GlobalExceptionHandler.ACCESS_DENIED, request, List.of()));
    }

    private void write(HttpServletResponse response, ApiError body) throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
