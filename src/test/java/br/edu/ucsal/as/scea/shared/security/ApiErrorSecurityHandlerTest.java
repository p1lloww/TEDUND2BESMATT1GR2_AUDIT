package br.edu.ucsal.as.scea.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Error body for requests refused by the security filters (GES-06): same {@code ApiError} as the
 * controllers, keeping the Bearer status and header (RFC 6750). The 401 through the real filter
 * chain is in {@code AuthControllerTest}; the 403 has no route to reach it before IDA-03.
 */
class ApiErrorSecurityHandlerTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ApiErrorSecurityHandler handler = new ApiErrorSecurityHandler(jsonMapper);

    @Test
    void invalidTokenAnswers401WithApiErrorAndTheBearerHeader() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(request(), response, new InvalidBearerTokenException("Jwt expired"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
        JsonNode body = body(response);
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("error").asString()).isEqualTo("Não autenticado");
        assertThat(body.get("message").asString()).isEqualTo("Autenticação necessária. Faça login novamente.");
        assertThat(body.get("path").asString()).isEqualTo("/institutions");
        assertThat(response.getContentAsString()).doesNotContain("Jwt expired");
    }

    @Test
    void insufficientProfileAnswers403WithApiError() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request(), response, new AccessDeniedException("Access Denied"));

        assertThat(response.getStatus()).isEqualTo(403);
        JsonNode body = body(response);
        assertThat(body.get("error").asString()).isEqualTo("Acesso negado");
        assertThat(body.get("message").asString()).isEqualTo("Você não tem permissão para esta operação.");
    }

    private static MockHttpServletRequest request() {
        return new MockHttpServletRequest("GET", "/institutions");
    }

    private JsonNode body(MockHttpServletResponse response) throws Exception {
        assertThat(response.getContentType()).startsWith("application/json");
        return jsonMapper.readTree(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
