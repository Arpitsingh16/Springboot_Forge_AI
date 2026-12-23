package com.lovable.builder.security;

import com.lovable.builder.config.AppProperties;
import com.lovable.builder.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

@Component
public class JwtService {

    private static final String CLAIM_USER_ID = "userId";
    private static final String CLAIM_ROLE = "role";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AppProperties appProperties;
    private final SecretKey signingKey;

    public JwtService(AppProperties appProperties) {
        this.appProperties = appProperties;
        String rawSecret = appProperties.getJwt().getSecretKey();
        if (rawSecret == null || rawSecret.isBlank()) {
            throw new IllegalStateException("JWT secret key must be configured via JWT_SECRET_KEY environment variable");
        }
        byte[] keyBytes = decodeKeyBytes(rawSecret.trim());
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT secret key must decode to at least 256 bits (32 bytes)");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(appProperties.getJwt().getAccessExpirationMs());
        String role = user.getSystemRole().name();
        return Jwts.builder()
                .issuer(appProperties.getJwt().getIssuer())
                .subject(user.getUsername())
                .claim(CLAIM_USER_ID, user.getId().toString())
                .claim(CLAIM_ROLE, role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    public JwtPrincipal verifyAccessToken(String token) {
        Claims claims = Jwts.parser()
                .requireIssuer(appProperties.getJwt().getIssuer())
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String userIdClaim = claims.get(CLAIM_USER_ID, String.class);
        if (userIdClaim == null || claims.getSubject() == null) {
            throw new IllegalArgumentException("JWT is missing required claims");
        }
        Long userId = Long.parseLong(userIdClaim);
        String role = claims.get(CLAIM_ROLE, String.class);
        if (role == null || role.isBlank()) {
            role = "USER";
        }
        return new JwtPrincipal(
                userId,
                claims.getSubject(),
                role,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashRefreshToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public long getAccessExpirationSeconds() {
        return appProperties.getJwt().getAccessExpirationMs() / 1000L;
    }

    public Instant calculateRefreshExpiry() {
        return Instant.now().plusMillis(appProperties.getJwt().getRefreshExpirationMs());
    }

    private byte[] decodeKeyBytes(String secret) {
        try {
            return Decoders.BASE64.decode(secret);
        } catch (RuntimeException ex) {
            return secret.getBytes(StandardCharsets.UTF_8);
        }
    }
}
