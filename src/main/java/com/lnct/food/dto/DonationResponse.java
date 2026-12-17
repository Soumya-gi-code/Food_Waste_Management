package com.lnct.food.dto;

import com.lnct.food.model.Donation;
import com.lnct.food.model.DonationStatus;

import java.time.LocalDateTime;

public record DonationResponse(Long id, Long donorId, String donorName, String donorPhone, String foodType,
                               String description, int quantity, String pickupLocation, LocalDateTime expiryTime,
                               DonationStatus status, boolean expired, long pendingRequests,
                               Long acceptedNgoId, String acceptedNgoName, LocalDateTime createdAt,
                               LocalDateTime collectedAt) {

    public static DonationResponse from(Donation d, long pendingRequests) {
        boolean contactVisible = d.getStatus() == DonationStatus.ACCEPTED || d.getStatus() == DonationStatus.COLLECTED;
        return new DonationResponse(d.getId(), d.getDonor().getId(), d.getDonor().getName(),
                contactVisible ? d.getDonor().getPhone() : null,
                d.getFoodType(), d.getDescription(), d.getQuantity(), d.getPickupLocation(), d.getExpiryTime(),
                d.getStatus(), d.getStatus() != DonationStatus.COLLECTED && !d.getExpiryTime().isAfter(LocalDateTime.now()),
                pendingRequests,
                d.getAcceptedNgo() != null ? d.getAcceptedNgo().getId() : null,
                d.getAcceptedNgo() != null ? d.getAcceptedNgo().getName() : null,
                d.getCreatedAt(), d.getCollectedAt());
    }
}
