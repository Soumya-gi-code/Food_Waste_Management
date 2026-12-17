package com.lnct.food.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public record DonationRequest(
        @NotBlank(message = "Food type is required") @Size(max = 100) String foodType,
        @Size(max = 500) String description,
        @NotNull(message = "Quantity is required") @Min(value = 1, message = "Quantity must be at least 1 serving") Integer quantity,
        @NotBlank(message = "Pickup location is required") @Size(max = 255) String pickupLocation,
        @NotNull(message = "Expiry time is required (yyyy-MM-ddTHH:mm)") LocalDateTime expiryTime) {
}
