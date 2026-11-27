package br.edu.ucsal.as.scea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * The skeleton of the audit-service (AUD-01): own database migrated by Flyway and the resource
 * server checking the token of the identity-service; the events arrive by RabbitMQ in the AUD-02.
 * Runs against a throwaway PostgreSQL (Testcontainers).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false",
        "scea.jwt.secret=" + AuditServiceApplicationTests.SECRET})
class AuditServiceApplicationTests {

    static final String SECRET = "test-secret-with-at-least-32-bytes-for-hs256";

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void flywayCreatesOnlyTheTablesOfTheAuditModule() {
        List<String> tables = jdbc.queryForList("""
                select table_name from information_schema.tables
                where table_schema = 'scea' and table_name <> 'flyway_schema_history' order by table_name""", String.class);

        assertThat(tables).containsExactly("audit_log");
    }

    /** The log only grows (D08): the migrations of the monolith keep blocking any change in the own database. */
    @Test
    void auditLogAcceptsInsertsButNoChanges() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into scea.audit_log (id, occurred_at, operation_type, entity_type, entity_id)
                values (?, now(), 'CREATE', 'Institution', ?)""", id, UUID.randomUUID());

        assertThat(jdbc.queryForObject("select count(*) from scea.audit_log where id = ?", Integer.class, id)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("update scea.audit_log set entity_type = 'X' where id = ?", id))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("delete from scea.audit_log where id = ?", id))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.execute("truncate scea.audit_log"))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select count(*) from scea.audit_log where id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void healthIsOpenForTheStartScripts() throws Exception {
        HttpResponse<String> response = send(get("/actuator/health"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void requestWithoutTokenIsRefused() throws Exception {
        assertThat(send(get("/audit-logs")).statusCode()).isEqualTo(401);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRefused() throws Exception {
        String forged = token("another-secret-with-at-least-32-bytes-long", Instant.now().plusSeconds(300));

        assertThat(send(get("/audit-logs").header("Authorization", "Bearer " + forged)).statusCode()).isEqualTo(401);
    }

    @Test
    void expiredTokenIsRefused() throws Exception {
        String expired = token(SECRET, Instant.now().minusSeconds(60));

        assertThat(send(get("/audit-logs").header("Authorization", "Bearer " + expired)).statusCode()).isEqualTo(401);
    }

    /** No controller yet (AUD-03): a valid token goes past the security filter and finds no route. */
    @Test
    void tokenOfTheIdentityServiceIsAccepted() throws Exception {
        String valid = token(SECRET, Instant.now().plusSeconds(300));

        assertThat(send(get("/audit-logs").header("Authorization", "Bearer " + valid)).statusCode()).isEqualTo(404);
    }

    /** CORS belongs to the gateway; a second Access-Control-Allow-Origin would make the browser refuse the answer. */
    @Test
    void serviceAddsNoCorsHeader() throws Exception {
        String valid = token(SECRET, Instant.now().plusSeconds(300));
        HttpResponse<String> response = send(get("/audit-logs")
                .header("Authorization", "Bearer " + valid)
                .header("Origin", "http://localhost:4200"));

        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    /** A token as the identity-service issues it: HS256, issuer "scea", the account in "sub", profiles in "roles". */
    private static String token(String secret, Instant expiresAt) {
        NimbusJwtEncoder encoder = NimbusJwtEncoder
                .withSecretKey(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("scea")
                .subject(UUID.randomUUID().toString())
                .issuedAt(expiresAt.minusSeconds(600))
                .expiresAt(expiresAt)
                .claim("roles", List.of("ADMIN"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
