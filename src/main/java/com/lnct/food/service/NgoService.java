package com.lnct.food.service;

import com.lnct.food.dto.NgoRequest;
import com.lnct.food.dto.NgoResponse;
import com.lnct.food.exception.ConflictException;
import com.lnct.food.exception.ResourceNotFoundException;
import com.lnct.food.model.Ngo;
import com.lnct.food.repository.NgoRepository;
import com.lnct.food.realtime.EventBroadcaster;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NgoService {

    private final NgoRepository ngoRepository;
    private final PasswordEncoder passwordEncoder;
    private final EventBroadcaster events;

    @Autowired
    public NgoService(NgoRepository ngoRepository, PasswordEncoder passwordEncoder, EventBroadcaster events) {
        this.ngoRepository = ngoRepository;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
    }

    @Transactional
    public NgoResponse register(NgoRequest r) {
        if (ngoRepository.existsByEmailIgnoreCase(r.email().trim())) {
            throw new ConflictException("An NGO with email " + r.email() + " is already registered");
        }
        if (ngoRepository.existsByRegistrationNumberIgnoreCase(r.registrationNumber().trim())) {
            throw new ConflictException("An NGO with registration number " + r.registrationNumber() + " already exists");
        }
        Ngo n = new Ngo();
        n.setName(r.name().trim());
        n.setRegistrationNumber(r.registrationNumber().trim().toUpperCase());
        n.setEmail(r.email().trim().toLowerCase());
        n.setPhone(r.phone());
        n.setPasswordHash(passwordEncoder.encode(r.password()));
        n.setAddress(r.address().trim());
        NgoResponse saved = NgoResponse.from(ngoRepository.save(n));
        events.change("USER_REGISTERED", null);   // the donor / NGO counters on the Impact page change
        return saved;
    }

    @Transactional(readOnly = true)
    public NgoResponse getById(Long id) {
        return NgoResponse.from(ngoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NGO " + id + " not found")));
    }
}
