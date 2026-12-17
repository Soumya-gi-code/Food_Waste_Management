package com.lnct.food.service;

import com.lnct.food.exception.UnauthorizedException;
import com.lnct.food.model.Donor;
import com.lnct.food.model.Ngo;
import com.lnct.food.repository.DonorRepository;
import com.lnct.food.repository.NgoRepository;
import com.lnct.food.security.AppUser;
import com.lnct.food.security.Role;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String BAD_LOGIN = "Wrong email or password";

    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AuthService(DonorRepository donorRepository, NgoRepository ngoRepository, PasswordEncoder passwordEncoder) {
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AppUser authenticate(Role role, String email, String rawPassword) {
        String mail = email.trim();
        if (role == Role.DONOR) {
            Donor d = donorRepository.findByEmailIgnoreCase(mail).orElseThrow(() -> new UnauthorizedException(BAD_LOGIN));
            check(rawPassword, d.getPasswordHash());
            return new AppUser(d.getId(), Role.DONOR, d.getName(), d.getEmail());
        }
        Ngo n = ngoRepository.findByEmailIgnoreCase(mail).orElseThrow(() -> new UnauthorizedException(BAD_LOGIN));
        check(rawPassword, n.getPasswordHash());
        return new AppUser(n.getId(), Role.NGO, n.getName(), n.getEmail());
    }

    private void check(String raw, String hash) {
        if (!passwordEncoder.matches(raw, hash)) {
            throw new UnauthorizedException(BAD_LOGIN);
        }
    }
}
