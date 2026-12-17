package com.lnct.food.dto;

import com.lnct.food.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record LoginRequest(
        @NotNull(message = "Role is required (DONOR or NGO)") Role role,
        @NotBlank(message = "Email is required") String email,
        @NotBlank(message = "Password is required") String password) {
}
