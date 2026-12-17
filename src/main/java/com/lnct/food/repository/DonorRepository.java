package com.lnct.food.repository;

import com.lnct.food.model.Donor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DonorRepository extends JpaRepository<Donor, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<Donor> findByEmailIgnoreCase(String email);
}
