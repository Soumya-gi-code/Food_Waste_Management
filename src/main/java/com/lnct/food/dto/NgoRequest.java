package com.lnct.food.dto;

import jakarta.validation.constraints.*;

public record NgoRequest(
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @NotBlank(message = "Registration number is required") @Size(max = 50) String registrationNumber,
        @NotBlank(message = "Email is required") @Email(message = "Email is not valid") String email,
        @NotBlank(message = "Phone is required") @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be 10 digits") String phone,
        @NotBlank(message = "Password is required") @Size(min = 6, max = 72, message = "Password must be 6 to 72 characters") String password,
        @NotBlank(message = "Address is required") @Size(max = 255) String address) {
}
