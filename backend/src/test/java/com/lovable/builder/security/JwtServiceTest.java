package com.lovable.builder.security;

import com.lovable.builder.config.AppProperties;
import com.lovable.builder.user.entity.SystemRole;
import com.lovable.builder.user.entity.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;
    private AppProperties props;

    @BeforeEach
    void setUp() {
        props = new AppProperties();
        props.getJwt().setSecretKey(Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
        props.getJwt().setIssuer("test-issuer");
        props.getJwt().setAccessExpirationMs(60_000L);
        jwtService = new JwtService(props);
    }

    @Test
    void generatesAndVerifiesAccessToken() {
        User user = User.builder()
                .id(42L)
                .username("alice@example.com")
                .name("Alice")
                .systemRole(SystemRole.USER)
                .build();

        String token = jwtService.generateAccessToken(user);
        JwtPrincipal principal = jwtService.verifyAccessToken(token);

        assertThat(principal.userId()).isEqualTo(42L);
        assertThat(principal.username()).isEqualTo("alice@example.com");
        assertThat(principal.systemRole()).isEqualTo("USER");
    }

    @Test
    void rejectsTamperedToken() {
        assertThatThrownBy(() -> jwtService.verifyAccessToken("not.a.valid.jwt"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTooShortSecretKey() {
        AppProperties bad = new AppProperties();
        bad.getJwt().setSecretKey("short");
        assertThatThrownBy(() -> new JwtService(bad))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void hashesRefreshTokenDeterministically() {
        String raw = jwtService.generateOpaqueRefreshToken();
        assertThat(raw).isNotBlank();
        assertThat(jwtService.hashRefreshToken(raw))
                .isEqualTo(jwtService.hashRefreshToken(raw))
                .hasSize(64)
                .isNotEqualTo(raw);
    }
}
