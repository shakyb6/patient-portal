package com.patientportal.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;

@Component
public class JwtAccessTokens {
    public static final Duration LIFETIME = Duration.ofMinutes(15);
    private static final String ISSUER = "patient-portal";
    private static final String AUDIENCE = "patient-portal-api";

    private final Clock clock;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    @Autowired
    public JwtAccessTokens(@Value("${portal.jwt.secret:}") String configuredSecret) {
        this(configuredSecret, Clock.systemUTC());
    }

    JwtAccessTokens(String configuredSecret, Clock clock) {
        this.clock = clock;
        SecretKey key = signingKey(configuredSecret);
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(ISSUER), this::validateAccessToken));
        this.decoder = jwtDecoder;
    }

    public String issue(String accountId) {
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(accountId)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(LIFETIME))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    private OAuth2TokenValidatorResult validateAccessToken(Jwt jwt) {
        Instant now = clock.instant();
        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();
        Instant notBefore = jwt.getNotBefore();
        if (issuedAt == null || expiresAt == null
                || issuedAt.isAfter(now)
                || !expiresAt.isAfter(issuedAt)
                || Duration.between(issuedAt, expiresAt).compareTo(LIFETIME) > 0
                || !now.isBefore(expiresAt)
                || (notBefore != null && now.isBefore(notBefore))
                || jwt.getSubject() == null || jwt.getSubject().isBlank()
                || jwt.getAudience() == null || !jwt.getAudience().contains(AUDIENCE)) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid access token", null));
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static SecretKey signingKey(String configuredSecret) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(configuredSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("PORTAL_JWT_SECRET must contain at least 32 Base64-encoded random bytes");
        }
        if (bytes.length < 32) {
            throw new IllegalStateException("PORTAL_JWT_SECRET must contain at least 32 Base64-encoded random bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
