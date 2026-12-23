package com.lovable.builder.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.List;

public record JwtPrincipal(
        Long userId,
        String username,
        String systemRole,
        List<GrantedAuthority> authorities
) {
}
