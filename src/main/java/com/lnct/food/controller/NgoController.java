package com.lnct.food.controller;

import com.lnct.food.dto.NgoRequest;
import com.lnct.food.dto.NgoResponse;
import com.lnct.food.dto.RequestResponse;
import com.lnct.food.exception.ForbiddenException;
import com.lnct.food.security.AppUser;
import com.lnct.food.service.DonationService;
import com.lnct.food.service.NgoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ngos")
public class NgoController {

    private final NgoService ngoService;
    private final DonationService donationService;

    @Autowired
    public NgoController(NgoService ngoService, DonationService donationService) {
        this.ngoService = ngoService;
        this.donationService = donationService;
    }

    /** POST /api/ngos - register an NGO. Public. */
    @PostMapping
    public ResponseEntity<NgoResponse> register(@Valid @RequestBody NgoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ngoService.register(request));
    }

    /** GET /api/ngos/{id}/requests - the requests this NGO made and their outcome (only the NGO itself). */
    @GetMapping("/{id}/requests")
    public List<RequestResponse> requests(@PathVariable Long id, @AuthenticationPrincipal AppUser user) {
        if (!id.equals(user.id())) {
            throw new ForbiddenException("You can only see your own requests");
        }
        return donationService.requestsByNgo(id);
    }
}
