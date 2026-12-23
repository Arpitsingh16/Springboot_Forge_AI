package com.lovable.builder.user.mapper;

import com.lovable.builder.user.dto.UserProfileResponse;
import com.lovable.builder.user.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "systemRole", expression = "java(user.getSystemRole().name())")
    UserProfileResponse toUserProfileResponse(User user);
}
