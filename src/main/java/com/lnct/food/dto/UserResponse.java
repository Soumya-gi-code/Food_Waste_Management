package com.lnct.food.dto;

import com.lnct.food.security.AppUser;
import com.lnct.food.security.Role;

public record UserResponse(Long id, Role role, String name, String email) {

    public static UserResponse from(AppUser u) {
        return new UserResponse(u.id(), u.role(), u.name(), u.email());
    }
}
