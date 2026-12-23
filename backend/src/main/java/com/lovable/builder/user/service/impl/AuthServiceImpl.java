package com.lovable.builder.user.service.impl;

import com.lovable.builder.common.error.ConflictException;
import com.lovable.builder.common.error.UnauthorizedException;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.security.JwtService;
import com.lovable.builder.user.dto.AuthResponse;
import com.lovable.builder.user.dto.LoginRequest;
import com.lovable.builder.user.dto.LogoutRequest;
import com.lovable.builder.user.dto.RefreshTokenRequest;
import com.lovable.builder.user.dto.SignupRequest;
import com.lovable.builder.user.entity.RefreshToken;
import com.lovable.builder.user.entity.SystemRole;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.mapper.UserMapper;
import com.lovable.builder.user.repository.RefreshTokenRepository;
import com.lovable.builder.user.repository.UserRepository;
import com.lovable.builder.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String normalizedEmail = request.username().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = User.builder()
                .username(normalizedEmail)
                .name(request.name().trim())
                .password(passwordEncoder.encode(request.password()))
                .systemRole(SystemRole.USER)
                .build();
        user = userRepository.save(user);

        return issueTokens(user);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.username().trim().toLowerCase(Locale.ROOT);
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = (User) authentication.getPrincipal();
        return issueTokens(user);
    }

    @Override
    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        String tokenHash = jwtService.hashRefreshToken(request.refreshToken().trim());
        Instant now = Instant.now();

        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (!stored.isActive(now)) {
            throw new UnauthorizedException("Refresh token expired or revoked");
        }

        User user = stored.getUser();
        if (user.getDeletedAt() != null) {
            throw new UnauthorizedException("User account is inactive");
        }

        // Rotate refresh token on every use
        stored.setRevokedAt(now);
        refreshTokenRepository.save(stored);

        return issueTokens(user);
    }

    @Override
    @Transactional
    public void logout(LogoutRequest request) {
        Instant now = Instant.now();
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            String tokenHash = jwtService.hashRefreshToken(request.refreshToken().trim());
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
                if (token.getRevokedAt() == null) {
                    token.setRevokedAt(now);
                    refreshTokenRepository.save(token);
                }
            });
            return;
        }
        currentUserService.getOptionalCurrentUserId()
                .ifPresent(userId -> refreshTokenRepository.revokeAllActiveByUserId(userId, now));
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(jwtService.hashRefreshToken(rawRefreshToken))
                .expiresAt(jwtService.calculateRefreshExpiry())
                .build();
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                jwtService.getAccessExpirationSeconds(),
                userMapper.toUserProfileResponse(user)
        );
    }
}
