package com.logistics.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Issues service tokens and validates the shared HTTP authentication contract. */
public final class JwtTokens {
    public static final String ISSUER = "https://distributed-order-processing.local";
    public static final String AUDIENCE = "distributed-order-processing";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtTokens(String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT signing key must contain at least 32 bytes");
        }
        var key = new SecretKeySpec(bytes, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        var verifier = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        verifier.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(ISSUER),
                jwt -> {
                    if (jwt.getExpiresAt() == null || jwt.getSubject() == null || jwt.getSubject().isBlank()
                            || jwt.getAudience() == null || !jwt.getAudience().contains(AUDIENCE)) {
                        return OAuth2TokenValidatorResult.failure(
                                new OAuth2Error("invalid_token", "Required JWT claims are missing or invalid", null));
                    }
                    return OAuth2TokenValidatorResult.success();
                }));
        decoder = verifier;
    }

    public String issue(String subject, Duration lifetime) {
        if (subject == null || subject.isBlank() || lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalArgumentException("JWT subject and positive lifetime are required");
        }
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(subject)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public JwtDecoder decoder() {
        return decoder;
    }
}
