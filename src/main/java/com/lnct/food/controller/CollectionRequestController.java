package com.lnct.food.controller;

import com.lnct.food.dto.DonationResponse;
import com.lnct.food.security.AppUser;
import com.lnct.food.service.DonationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Shortcuts for the logged-in donor to accept or reject one specific NGO request. */
@RestController
@RequestMapping("/api/requests")
public class CollectionRequestController {

    private final DonationService donationService;

    @Autowired
    public CollectionRequestController(DonationService donationService) {
        this.donationService = donationService;
    }

    /** PUT /api/requests/{requestId}/accept */
    @PutMapping("/{requestId}/accept")
    public DonationResponse accept(@PathVariable Long requestId, @AuthenticationPrincipal AppUser user) {
        return donationService.acceptRequest(requestId, user.id());
    }

    /** PUT /api/requests/{requestId}/reject */
    @PutMapping("/{requestId}/reject")
    public DonationResponse reject(@PathVariable Long requestId, @AuthenticationPrincipal AppUser user) {
        return donationService.rejectRequest(requestId, user.id());
    }
}
