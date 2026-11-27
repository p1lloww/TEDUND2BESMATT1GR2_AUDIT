package br.edu.ucsal.as.scea.shared.security;

import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Reads the login token issued by the identity-service (IDA-02, D09, D49): a JWT signed with HS256
 * and the secret shared by every service ({@code SCEA_JWT_SECRET}).
 */
@Configuration
public class JwtConfig {

    /** Issuer written by the identity-service in every token. */
    static final String ISSUER = "scea";

    /** Claim of the token with the profiles of the account, e.g. {@code ["USER", "COLLABORATOR"]}. */
    static final String ROLES_CLAIM = "roles";

    /** HS256 needs a key of at least 256 bits. */
    private static final int MIN_SECRET_BYTES = 32;

    /** Checks the signature, the expiration and that the token was issued by the SCEA. */
    @Bean
    JwtDecoder jwtDecoder(@Value("${scea.jwt.secret:}") String secret) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey(secret)).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    /** Picked up by the resource server: {@code roles} instead of {@code scope}, prefix {@code ROLE_}. */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    /**
     * Stops the startup with a clear message when the secret is missing or too short: a weak key
     * would let anyone forge a token, and a different one would refuse every token of the identity-service.
     */
    static SecretKey secretKey(String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("SCEA_JWT_SECRET must have at least " + MIN_SECRET_BYTES
                    + " bytes and be the same in every service (copy it from the .env.example)");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
