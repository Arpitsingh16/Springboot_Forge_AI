package com.lovable.builder.security;

import com.lovable.builder.common.error.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUserService {

    public Long getCurrentUserId() {
        return getCurrentPrincipal()
                .map(JwtPrincipal::userId)
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));
    }

    public Optional<Long> getOptionalCurrentUserId() {
        return getCurrentPrincipal().map(JwtPrincipal::userId);
    }

    public Optional<JwtPrincipal> getCurrentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        if (authentication.getPrincipal() instanceof JwtPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }
}
