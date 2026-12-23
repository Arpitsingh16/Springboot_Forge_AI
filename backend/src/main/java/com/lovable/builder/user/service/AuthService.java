package com.lovable.builder.user.service;

import com.lovable.builder.user.dto.AuthResponse;
import com.lovable.builder.user.dto.LoginRequest;
import com.lovable.builder.user.dto.LogoutRequest;
import com.lovable.builder.user.dto.RefreshTokenRequest;
import com.lovable.builder.user.dto.SignupRequest;

public interface AuthService {
    AuthResponse signup(SignupRequest request);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(RefreshTokenRequest request);

    void logout(LogoutRequest request);
}
