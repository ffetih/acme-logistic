package io.tech.siose.acme.logistic.shipment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

@DisplayName("Tokens must come from tenant acme and be issued to acme-logistic (ADR-0011)")
class TokenValidatorTest {

    private static final String ACME = "http://id.localtest.me:8080/realms/acme";
    private final OAuth2TokenValidator<Jwt> validator =
            SecurityConfiguration.jwtValidator(ACME, Set.of("acme-logistic"));

    @Test
    @DisplayName("Accepts an acme token issued to acme-logistic")
    void acceptsOwnClient() {
        assertThat(validator.validate(jwt(ACME, "acme-logistic")).hasErrors()).isFalse();
    }

    @Test
    @DisplayName("Rejects an acme token issued to another app, e.g. acme-reporting")
    void rejectsOtherClient() {
        assertThat(validator.validate(jwt(ACME, "acme-reporting")).hasErrors()).isTrue();
    }

    @Test
    @DisplayName("Rejects a token from another tenant's issuer")
    void rejectsOtherIssuer() {
        assertThat(validator
                        .validate(jwt("http://id.localtest.me:8080/realms/beta", "acme-logistic"))
                        .hasErrors())
                .isTrue();
    }

    private static Jwt jwt(String issuer, String azp) {
        return Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject("user-1")
                .claim("azp", azp)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }
}
