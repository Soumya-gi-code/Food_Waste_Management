package com.lnct.food.dto;

import com.lnct.food.model.Donor;
import com.lnct.food.model.DonorType;

public record DonorResponse(Long id, String name, DonorType donorType, String email, String phone, String address) {

    public static DonorResponse from(Donor d) {
        return new DonorResponse(d.getId(), d.getName(), d.getDonorType(), d.getEmail(), d.getPhone(), d.getAddress());
    }
}
