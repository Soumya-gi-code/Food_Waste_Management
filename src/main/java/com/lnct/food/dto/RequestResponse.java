package com.lnct.food.dto;

import com.lnct.food.model.CollectionRequest;
import com.lnct.food.model.RequestStatus;

import java.time.LocalDateTime;

public record RequestResponse(Long id, Long donationId, String foodType, int quantity, String pickupLocation,
                              Long donorId, String donorName, String donorPhone,
                              Long ngoId, String ngoName, String ngoPhone,
                              RequestStatus status, String message, LocalDateTime requestedAt,
                              LocalDateTime respondedAt) {

    /** Phone numbers are shared only once the donor has accepted the request. */
    public static RequestResponse from(CollectionRequest r) {
        boolean accepted = r.getStatus() == RequestStatus.ACCEPTED;
        var d = r.getDonation();
        return new RequestResponse(r.getId(), d.getId(), d.getFoodType(), d.getQuantity(), d.getPickupLocation(),
                d.getDonor().getId(), d.getDonor().getName(), accepted ? d.getDonor().getPhone() : null,
                r.getNgo().getId(), r.getNgo().getName(), accepted ? r.getNgo().getPhone() : null,
                r.getStatus(), r.getMessage(), r.getRequestedAt(), r.getRespondedAt());
    }
}
