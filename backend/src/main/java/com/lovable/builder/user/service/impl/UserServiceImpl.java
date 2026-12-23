package com.lovable.builder.user.service.impl;

import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.user.dto.UserProfileResponse;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.mapper.UserMapper;
import com.lovable.builder.user.repository.UserRepository;
import com.lovable.builder.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService, UserDetailsService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUserProfile() {
        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
        return userMapper.toUserProfileResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsernameIgnoreCaseAndDeletedAtIsNull(username.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
}
