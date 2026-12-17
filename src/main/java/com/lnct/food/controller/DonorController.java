package com.lnct.food.controller;

import com.lnct.food.dto.DonationResponse;
import com.lnct.food.dto.DonorRequest;
import com.lnct.food.dto.DonorResponse;
import com.lnct.food.exception.ForbiddenException;
import com.lnct.food.security.AppUser;
import com.lnct.food.service.DonationService;
import com.lnct.food.service.DonorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/donors")
public class DonorController {

    private final DonorService donorService;
    private final DonationService donationService;

    @Autowired
    public DonorController(DonorService donorService, DonationService donationService) {
        this.donorService = donorService;
        this.donationService = donationService;
    }

    /** POST /api/donors - register a donor (restaurant, hostel, hotel, event organizer...). Public. */
    @PostMapping
    public ResponseEntity<DonorResponse> register(@Valid @RequestBody DonorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(donorService.register(request));
    }

    /** GET /api/donors/{id}/donations - everything this donor has posted (only the donor themself). */
    @GetMapping("/{id}/donations")
    public List<DonationResponse> donations(@PathVariable Long id, @AuthenticationPrincipal AppUser user) {
        if (!id.equals(user.id())) {
            throw new ForbiddenException("You can only see your own donations");
        }
        return donationService.byDonor(id);
    }
}
