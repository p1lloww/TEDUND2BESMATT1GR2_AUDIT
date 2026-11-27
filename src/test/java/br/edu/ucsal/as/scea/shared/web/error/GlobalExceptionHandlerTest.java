package br.edu.ucsal.as.scea.shared.web.error;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.exception.UnauthenticatedException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.shared.web.sanitization.NoSanitization;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the API standard (GES-06) through a controller that exists only in this test.
 */
// Classes nested in tests are skipped by Spring Boot's component scan, hence the @Import.
@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestController.class)
@Import({GlobalExceptionHandlerTest.TestController.class, WebSecurityTestConfig.class})
// Every route needs a logged-in account since IDA-03; the error format is the same for any profile.
@WithMockUser
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mvc;

    // ---------------------------------------------------------------- validation

    @Test
    void requiredAndInvalidFieldsReturn400WithPortugueseMessages() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \", \"email\": \"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Requisição inválida"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_FIELDS))
                .andExpect(jsonPath("$.path").value("/test"))
                .andExpect(jsonPath("$.fields[*].field").value(contains("email", "name")))
                .andExpect(jsonPath("$.fields[?(@.field == 'name')].message").value(hasItem("Campo obrigatório.")))
                .andExpect(jsonPath("$.fields[?(@.field == 'email')].message").value(hasItem("E-mail inválido.")));
    }

    @Test
    void maxSizeUsesDefaultMessage() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Nome muito comprido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("name"))
                .andExpect(jsonPath("$.fields[0].message").value("Deve ter entre 0 e 10 caracteres."));
    }

    @Test
    void unknownJsonFieldIsRefused() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Ana\", \"admin\": true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.UNKNOWN_FIELDS))
                .andExpect(jsonPath("$.fields[0].field").value("admin"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_BODY));
    }

    @Test
    void missingRequiredParameterReturns400() throws Exception {
        mvc.perform(get("/test/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("term"))
                .andExpect(jsonPath("$.fields[0].message").value("Parâmetro obrigatório."));
    }

    @Test
    void invalidParameterReturns400WithParameterName() throws Exception {
        mvc.perform(get("/test/page").param("term", "laboratorio"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_FIELDS))
                .andExpect(jsonPath("$.fields[0].field").value("term"))
                .andExpect(jsonPath("$.fields[0].message").value("Deve ter entre 0 e 5 caracteres."));
    }

    @Test
    void parameterOfWrongTypeReturns400() throws Exception {
        mvc.perform(get("/test/number").param("value", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("value"))
                .andExpect(jsonPath("$.fields[0].message").value("Valor em formato inválido."));
    }

    @Test
    void bodyValueOfWrongTypeReturns400WithField() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON).content("{\"name\": [\"Ana\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_FIELDS))
                .andExpect(jsonPath("$.fields[0].field").value("name"))
                .andExpect(jsonPath("$.fields[0].message").value("Valor em formato inválido."));
    }

    @Test
    void validationOutsideTheControllerReturns400() throws Exception {
        mvc.perform(get("/test/service-validation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_FIELDS))
                .andExpect(jsonPath("$.fields[0].field").value("name"))
                .andExpect(jsonPath("$.fields[0].message").value("Campo obrigatório."));
    }

    // ---------------------------------------------------------------- sanitization

    @Test
    void bodyTextIsSanitizedExceptMarkedFields() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  Ana\\u0000 \", \"password\": \" <s3nh@> \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana"))
                .andExpect(jsonPath("$.password").value(" <s3nh@> "));
    }

    @Test
    void queryParameterIsSanitized() throws Exception {
        mvc.perform(get("/test/search").param("term", "  lab\u0000 "))
                .andExpect(status().isOk())
                .andExpect(content().string("lab"));
    }

    // ---------------------------------------------------------------- business exceptions

    @Test
    void resourceNotFoundReturns404() throws Exception {
        mvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("IES não encontrada."));
    }

    @Test
    void businessRuleReturns422WithField() throws Exception {
        mvc.perform(get("/test/rule"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.message").value("A IES informada está inativa."))
                .andExpect(jsonPath("$.fields[0].field").value("institutionId"));
    }

    @Test
    void conflictReturns409() throws Exception {
        mvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe uma IES com esta sigla."));
    }

    @Test
    void unauthenticatedReturns401WithTheServiceMessage() throws Exception {
        mvc.perform(get("/test/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Não autenticado"))
                .andExpect(jsonPath("$.message").value("E-mail ou senha inválidos."));
    }

    // ---------------------------------------------------------------- Spring Security inside MVC

    @Test
    void springAuthenticationExceptionReturns401InsteadOf500() throws Exception {
        mvc.perform(get("/test/authentication"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Não autenticado"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.UNAUTHENTICATED))
                .andExpect(content().string(not(containsString("SecurityContext"))));
    }

    @Test
    void accessDeniedReturns403InsteadOf500() throws Exception {
        mvc.perform(get("/test/denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Acesso negado"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.ACCESS_DENIED));
    }

    @Test
    void databaseConstraintViolationReturns409WithoutDetails() throws Exception {
        mvc.perform(get("/test/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflito"))
                .andExpect(content().string(not(containsString("uq_academic"))));
    }

    // ---------------------------------------------------------------- HTTP and unexpected errors

    @Test
    void unexpectedErrorReturns500WithoutLeakingDetails() throws Exception {
        mvc.perform(get("/test/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INTERNAL_ERROR))
                .andExpect(content().string(not(containsString("internal secret"))));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mvc.perform(put("/test/search"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").value("Método não permitido"));
    }

    @Test
    void unsupportedContentTypeReturns415() throws Exception {
        mvc.perform(post("/test").contentType(MediaType.TEXT_PLAIN).content("name=Ana"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void unknownPathReturns404() throws Exception {
        mvc.perform(get("/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Não encontrado"))
                .andExpect(jsonPath("$.message").value("Endereço não encontrado."));
    }

    @Test
    void springClientErrorKeepsItsStatus() throws Exception {
        mvc.perform(get("/test/gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.status").value(410))
                .andExpect(jsonPath("$.message").value("Não foi possível processar a requisição."));
    }

    // ---------------------------------------------------------------- test controller

    public record TestInput(
            @NotBlank @Size(max = 10) String name,
            @Email String email,
            @NoSanitization String password) {
    }

    @RestController
    @RequestMapping("/test")
    public static class TestController {

        private final Validator validator;

        public TestController(Validator validator) {
            this.validator = validator;
        }

        @PostMapping
        public TestInput echo(@Valid @RequestBody TestInput input) {
            return input;
        }

        @GetMapping("/search")
        public String search(@RequestParam String term) {
            return term;
        }

        @GetMapping("/page")
        public String page(@RequestParam @Size(max = 5) String term) {
            return term;
        }

        @GetMapping("/number")
        public int number(@RequestParam int value) {
            return value;
        }

        /** Simulates a service annotated with {@code @Validated} that receives an invalid object. */
        @GetMapping("/service-validation")
        public void serviceValidation() {
            throw new ConstraintViolationException(validator.validate(new TestInput("", null, null)));
        }

        @GetMapping("/gone")
        public void gone() {
            throw new ResponseStatusException(HttpStatus.GONE);
        }

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException("IES não encontrada.");
        }

        @GetMapping("/rule")
        public void rule() {
            throw new BusinessRuleException("institutionId", "A IES informada está inativa.");
        }

        @GetMapping("/conflict")
        public void conflict() {
            throw new ConflictException("acronym", "Já existe uma IES com esta sigla.");
        }

        @GetMapping("/integrity")
        public void integrity() {
            throw new DataIntegrityViolationException("duplicate key violates uq_academic_institution_acronym");
        }

        @GetMapping("/unauthenticated")
        public void unauthenticated() {
            throw new UnauthenticatedException("E-mail ou senha inválidos.");
        }

        /** What method security throws when there is no authenticated account (IDA-03). */
        @GetMapping("/authentication")
        public void authentication() {
            throw new AuthenticationCredentialsNotFoundException("An Authentication object was not found in the SecurityContext");
        }

        /** What {@code @PreAuthorize} throws when the profile is not enough (IDA-03). */
        @GetMapping("/denied")
        public void denied() {
            throw new AccessDeniedException("Access Denied");
        }

        @GetMapping("/error")
        public void error() {
            throw new IllegalStateException("internal secret");
        }
    }
}
