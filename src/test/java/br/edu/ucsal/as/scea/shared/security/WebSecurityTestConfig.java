package br.edu.ucsal.as.scea.shared.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Puts the real filter chain into {@code @WebMvcTest} slices, which do not scan
 * {@code @Configuration} classes: without it they would run with Spring Boot's default chain.
 *
 * <p>The token pieces belong to the Identity and Access module and stay out of the slice: the
 * decoder here refuses every token. To call a route as an authenticated account, use
 * {@code SecurityMockMvcRequestPostProcessors.jwt()}, which skips the decoder.
 */
@TestConfiguration
@Import(SecurityConfig.class)
public class WebSecurityTestConfig {

    @Bean
    JwtDecoder jwtDecoder() {
        return token -> {
            throw new BadJwtException("The test decoder accepts no token");
        };
    }
}
