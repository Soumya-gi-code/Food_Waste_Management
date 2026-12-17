package com.lnct.food.service;

import com.lnct.food.dto.DonorRequest;
import com.lnct.food.dto.DonorResponse;
import com.lnct.food.exception.ConflictException;
import com.lnct.food.exception.ResourceNotFoundException;
import com.lnct.food.model.Donor;
import com.lnct.food.repository.DonorRepository;
import com.lnct.food.realtime.EventBroadcaster;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonorService {

    private final DonorRepository donorRepository;
    private final PasswordEncoder passwordEncoder;
    private final EventBroadcaster events;

    @Autowired
    public DonorService(DonorRepository donorRepository, PasswordEncoder passwordEncoder, EventBroadcaster events) {
        this.donorRepository = donorRepository;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
    }

    @Transactional
    public DonorResponse register(DonorRequest r) {
        if (donorRepository.existsByEmailIgnoreCase(r.email().trim())) {
            throw new ConflictException("A donor with email " + r.email() + " is already registered");
        }
        Donor d = new Donor();
        d.setName(r.name().trim());
        d.setDonorType(r.donorType());
        d.setEmail(r.email().trim().toLowerCase());
        d.setPhone(r.phone());
        d.setPasswordHash(passwordEncoder.encode(r.password()));
        d.setAddress(r.address().trim());
        DonorResponse saved = DonorResponse.from(donorRepository.save(d));
        events.change("USER_REGISTERED", null);   // the donor / NGO counters on the Impact page change
        return saved;
    }

    @Transactional(readOnly = true)
    public DonorResponse getById(Long id) {
        return DonorResponse.from(donorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Donor " + id + " not found")));
    }
}
