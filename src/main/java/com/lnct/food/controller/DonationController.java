package com.lnct.food.controller;

import com.lnct.food.dto.*;
import com.lnct.food.model.DonationStatus;
import com.lnct.food.security.AppUser;
import com.lnct.food.service.DonationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/donations")
public class DonationController {

    private final DonationService donationService;

    @Autowired
    public DonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    /** POST /api/donations - a logged-in DONOR posts surplus food. */
    @PostMapping
    public ResponseEntity<DonationResponse> create(@Valid @RequestBody DonationRequest request,
                                                   @AuthenticationPrincipal AppUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(donationService.create(user.id(), request));
    }

    /** GET /api/donations?status=COLLECTED - every donation, optionally filtered by status. */
    @GetMapping
    public List<DonationResponse> list(@RequestParam(required = false) DonationStatus status) {
        return donationService.findAll(status);
    }

    /** GET /api/donations/available - open, non-expired donations that NGOs can request. */
    @GetMapping("/available")
    public List<DonationResponse> available() {
        return donationService.available();
    }

    /** GET /api/donations/statistics - totals and collected quantity. */
    @GetMapping("/statistics")
    public StatisticsResponse statistics() {
        return donationService.statistics();
    }

    /** GET /api/donations/leaderboard - top donors and NGOs by servings really collected. */
    @GetMapping("/leaderboard")
    public LeaderboardResponse leaderboard() {
        return donationService.leaderboard();
    }

    @GetMapping("/{id}")
    public DonationResponse get(@PathVariable Long id) {
        return donationService.getById(id);
    }

    /** POST /api/donations/{id}/request - a logged-in NGO asks to collect the food. */
    @PostMapping("/{id}/request")
    public ResponseEntity<RequestResponse> request(@PathVariable Long id, @Valid @RequestBody RequestCreate body,
                                                   @AuthenticationPrincipal AppUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(donationService.requestCollection(id, user.id(), body));
    }

    /** GET /api/donations/{id}/requests - the owning donor reviews who asked for the food. */
    @GetMapping("/{id}/requests")
    public List<RequestResponse> requests(@PathVariable Long id, @AuthenticationPrincipal AppUser user) {
        return donationService.requestsForDonation(id, user.id());
    }

    /**
     * PUT /api/donations/{id}/status - the owning donor moves the donation forward:
     * ACCEPTED (+requestId) accepts an NGO, AVAILABLE rejects pending requests, COLLECTED confirms pickup.
     */
    @PutMapping("/{id}/status")
    public DonationResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest body,
                                         @AuthenticationPrincipal AppUser user) {
        return donationService.updateStatus(id, user.id(), body);
    }
}
