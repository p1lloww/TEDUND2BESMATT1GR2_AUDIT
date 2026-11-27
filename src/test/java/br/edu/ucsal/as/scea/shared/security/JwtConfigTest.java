package br.edu.ucsal.as.scea.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtConfigTest {

    @Test
    void missingSecretStopsTheStartupWithAClearMessage() {
        assertThatThrownBy(() -> JwtConfig.secretKey(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SCEA_JWT_SECRET");
    }

    @Test
    void secretShorterThan256BitsIsRefused() {
        assertThatThrownBy(() -> JwtConfig.secretKey("0123456789012345678901234567890")) // 31 bytes
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void secretOf256BitsIsAccepted() {
        assertThat(JwtConfig.secretKey("01234567890123456789012345678901").getAlgorithm()).isEqualTo("HmacSHA256");
    }
}
