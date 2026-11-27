package br.edu.ucsal.as.scea.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * The filter chain in front of every request (RNF007, RNF010, D09, D49).
 *
 * <p>This service is a resource server: it never sees a password and issues no token. The token is
 * issued by the identity-service at the login and checked here on each request by the
 * {@code JwtDecoder} of {@link JwtConfig}: signature, expiration and issuer. Whether the token was
 * revoked (logout, profile taken away) is checked once, at the gateway, against the accounts of the
 * identity-service (INF-03).
 *
 * <p>Stateless: no HTTP session. CSRF is off because the token travels in the {@code Authorization}
 * header, which the browser never sends by itself. No CORS here: only the gateway talks to the browser,
 * and a second {@code Access-Control-Allow-Origin} added by this service would make the browser refuse
 * the answer.
 *
 * <p>Authorization in two layers (IDA-03):
 * <ol>
 *   <li>here: every route requires a valid token, except the error page, the health check (for the
 *       start scripts) and, in development, the Swagger. A request without token gets 401;</li>
 *   <li>on the controllers: {@code @PreAuthorize} with {@link AccessProfiles} says which profile
 *       may call each route. A valid token with another profile gets 403.</li>
 * </ol>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Swagger (GES-06): open in development; the {@code prod} profile turns it off (404). */
    private static final String[] SWAGGER = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean
    public ApiErrorSecurityHandler apiErrorSecurityHandler(JsonMapper jsonMapper) {
        return new ApiErrorSecurityHandler(jsonMapper);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ApiErrorSecurityHandler errors) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(SWAGGER).permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        // Error dispatches of the servlet container carry the original status.
                        .requestMatchers("/error").permitAll()
                        // Everything else needs a valid token; the profile is checked on the controller.
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors));
        return http.build();
    }
}
