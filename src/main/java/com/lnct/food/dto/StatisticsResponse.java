package com.lnct.food.dto;

public record StatisticsResponse(long totalDonations, long totalQuantity,
                                 long availableDonations, long requestedDonations,
                                 long acceptedDonations, long collectedDonations,
                                 long collectedQuantity, long expiredUnclaimedDonations,
                                 long totalDonors, long totalNgos) {
}
