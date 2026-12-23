package com.lovable.builder.user.service.impl;

import com.lovable.builder.common.error.ConflictException;
import com.lovable.builder.common.error.UnauthorizedException;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.security.JwtService;
import com.lovable.builder.user.dto.AuthResponse;
import com.lovable.builder.user.dto.RefreshTokenRequest;
import com.lovable.builder.user.dto.SignupRequest;
import com.lovable.builder.user.dto.UserProfileResponse;
import com.lovable.builder.user.entity.RefreshToken;
import com.lovable.builder.user.entity.SystemRole;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.mapper.UserMapper;
import com.lovable.builder.user.repository.RefreshTokenRepository;
import com.lovable.builder.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void signupThrowsConflictWhenEmailAlreadyExists() {
        when(userRepository.existsByUsernameIgnoreCase("dup@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(new SignupRequest("DUP@example.com", "Dup", "password123")))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void signupNormalizesEmailHashesPasswordAndIssuesTokens() {
        User saved = User.builder()
                .id(7L)
                .username("new@example.com")
                .name("New User")
                .password("encoded")
                .systemRole(SystemRole.USER)
                .build();

        when(userRepository.existsByUsernameIgnoreCase("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenReturn(saved);
        when(jwtService.generateAccessToken(saved)).thenReturn("access-jwt");
        when(jwtService.generateOpaqueRefreshToken()).thenReturn("raw-refresh");
        when(jwtService.hashRefreshToken("raw-refresh")).thenReturn("hashed-refresh");
        when(jwtService.calculateRefreshExpiry()).thenReturn(Instant.now().plusSeconds(3600));
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(userMapper.toUserProfileResponse(saved))
                .thenReturn(new UserProfileResponse(7L, "new@example.com", "New User", "USER"));

        AuthResponse response = authService.signup(new SignupRequest("NEW@example.com", "New User", "password123"));

        assertThat(response.token()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isEqualTo("raw-refresh");
        assertThat(response.user().id()).isEqualTo(7L);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void refreshRejectsRevokedToken() {
        RefreshToken revoked = RefreshToken.builder()
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revokedAt(Instant.now().minusSeconds(10))
                .build();

        when(jwtService.hashRefreshToken("raw")).thenReturn("hash");
        when(refreshTokenRepository.findByTokenHash("hash")).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("raw")))
                .isInstanceOf(UnauthorizedException.class);
    }
}
