package com.logistics.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class JwtTokensTest {
    private final String secret = UUID.randomUUID().toString() + UUID.randomUUID();
    private final JwtTokens tokens = new JwtTokens(secret);

    @Test
    void issuesAndValidatesBearerToken() {
        Jwt jwt = tokens.decoder().decode(tokens.issue("developer", Duration.ofHours(1)));
        assertThat(jwt.getSubject()).isEqualTo("developer");
        assertThat(jwt.getAudience()).containsExactly(JwtTokens.AUDIENCE);
        assertThat(jwt.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    void rejectsAnotherSigningKeyAndMalformedToken() {
        var other = new JwtTokens(UUID.randomUUID().toString() + UUID.randomUUID());
        assertThatThrownBy(() -> tokens.decoder().decode(other.issue("developer", Duration.ofHours(1))))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> tokens.decoder().decode("not-a-token")).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> new JwtTokens("short")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsExpiredTokensMissingExpirationAndWrongAudienceOrIssuer() {
        Instant now = Instant.now();
        assertRejected(claims().issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(1)).build());
        assertRejected(claims().build());
        assertRejected(claims().expiresAt(now.plusSeconds(60)).audience(List.of("other")).build());
        assertRejected(claims().expiresAt(now.plusSeconds(60)).issuer("https://other.local").build());
    }

    private JwtClaimsSet.Builder claims() {
        return JwtClaimsSet.builder().issuer(JwtTokens.ISSUER).subject("developer")
                .audience(List.of(JwtTokens.AUDIENCE));
    }

    private void assertRejected(JwtClaimsSet claims) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        assertThatThrownBy(() -> tokens.decoder().decode(token)).isInstanceOf(JwtException.class);
    }
}
