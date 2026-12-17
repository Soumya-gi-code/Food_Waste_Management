package com.lnct.food.dto;

import jakarta.validation.constraints.Size;

public record RequestCreate(
        @Size(max = 300) String message) {
}
