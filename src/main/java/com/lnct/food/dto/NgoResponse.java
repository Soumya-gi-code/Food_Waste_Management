package com.lnct.food.dto;

import com.lnct.food.model.Ngo;

public record NgoResponse(Long id, String name, String registrationNumber, String email, String phone, String address) {

    public static NgoResponse from(Ngo n) {
        return new NgoResponse(n.getId(), n.getName(), n.getRegistrationNumber(), n.getEmail(), n.getPhone(), n.getAddress());
    }
}
