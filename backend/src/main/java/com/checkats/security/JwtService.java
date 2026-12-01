package com.checkats.security;

import com.checkats.config.AppProperties;
import com.checkats.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class JwtService {

    public static final String ISSUER = "check-ats";
    /** Ties a token to the password it was issued for; changing or resetting the password invalidates it. */
    public static final String PASSWORD_VERSION_CLAIM = "pwv";

    private final JwtEncoder jwtEncoder;
    private final AppProperties properties;

    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.security().jwtExpirationMinutes(), ChronoUnit.MINUTES);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("mobile", user.getMobile())
                .claim(PASSWORD_VERSION_CLAIM, passwordVersion(user))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    public static long passwordVersion(User user) {
        return user.getPasswordChangedAt() != null ? user.getPasswordChangedAt().toEpochMilli() : 0L;
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
