package com.lnct.food.dto;

import com.lnct.food.model.DonationStatus;
import jakarta.validation.constraints.NotNull;

/**
 * The donor is taken from the login, only the owner of a donation may change it.
 * status   - ACCEPTED (needs requestId), AVAILABLE (reject: requestId optional, default all pending), COLLECTED
 */
public record StatusUpdateRequest(
        @NotNull(message = "Status is required (ACCEPTED, AVAILABLE, COLLECTED)") DonationStatus status,
        Long requestId) {
}
