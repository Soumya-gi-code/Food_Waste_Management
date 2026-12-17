package com.lnct.food.repository;

import com.lnct.food.model.CollectionRequest;
import com.lnct.food.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CollectionRequestRepository extends JpaRepository<CollectionRequest, Long> {

    List<CollectionRequest> findByDonationIdOrderByRequestedAtAsc(Long donationId);

    List<CollectionRequest> findByDonationIdAndStatus(Long donationId, RequestStatus status);

    List<CollectionRequest> findByNgoIdOrderByRequestedAtDesc(Long ngoId);

    boolean existsByDonationIdAndNgoIdAndStatus(Long donationId, Long ngoId, RequestStatus status);
}
