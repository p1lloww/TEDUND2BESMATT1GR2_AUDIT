package br.edu.ucsal.as.scea.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Authorization by profile (IDA-03, RNF010), with the real filter chain and a
 * controller that has one route per profile. The real routes of each module are tested in their
 * controller tests; this one shows the rule works for the three profiles of D04.
 */
// Classes nested in tests are skipped by Spring Boot's component scan, hence the @Import.
@WebMvcTest(controllers = ProfileAuthorizationTest.ProfileController.class)
@Import({ProfileAuthorizationTest.ProfileController.class, WebSecurityTestConfig.class})
class ProfileAuthorizationTest {

    @Autowired
    private MockMvc mvc;

    // ---------------------------------------------------------------- no token (401)

    @Test
    void requestWithoutTokenIsRefusedWith401AndApiError() throws Exception {
        mvc.perform(get("/profile-test/user"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Não autenticado"));
    }

    // ---------------------------------------------------------------- one route per profile

    @Test
    void administratorRoute() throws Exception {
        mvc.perform(get("/profile-test/admin").with(account("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/profile-test/admin").with(account("USER", "COLLABORATOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Acesso negado"));
    }

    @Test
    void collaboratorRoute() throws Exception {
        mvc.perform(get("/profile-test/collaborator").with(account("USER", "COLLABORATOR"))).andExpect(status().isOk());
        mvc.perform(get("/profile-test/collaborator").with(account("USER"))).andExpect(status().isForbidden());
        // ADMIN is not COLLABORATOR: the profiles do not include one another (D04).
        mvc.perform(get("/profile-test/collaborator").with(account("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void userRoute() throws Exception {
        mvc.perform(get("/profile-test/user").with(account("USER"))).andExpect(status().isOk());
        mvc.perform(get("/profile-test/user").with(account("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void tokenWithoutAnyProfileIsRefused() throws Exception {
        mvc.perform(get("/profile-test/user").with(account())).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- helpers

    /** A valid token with the given profiles, as the JWT converter of IDA-02 would build it. */
    private static RequestPostProcessor account(String... roles) {
        return jwt().authorities(Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toArray(GrantedAuthority[]::new));
    }

    @RestController
    @RequestMapping("/profile-test")
    public static class ProfileController {

        @GetMapping("/admin")
        @PreAuthorize(AccessProfiles.ADMIN)
        public String admin() {
            return "ok";
        }

        @GetMapping("/collaborator")
        @PreAuthorize(AccessProfiles.COLLABORATOR)
        public String collaborator() {
            return "ok";
        }

        @GetMapping("/user")
        @PreAuthorize(AccessProfiles.USER)
        public String user() {
            return "ok";
        }
    }
}
