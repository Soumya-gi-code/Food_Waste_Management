package com.lnct.food.repository;

import com.lnct.food.model.Donation;
import com.lnct.food.model.DonationStatus;
import com.lnct.food.dto.LeaderboardEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DonationRepository extends JpaRepository<Donation, Long> {

    /** Donations an NGO can still ask for: open status and not yet expired. */
    List<Donation> findByStatusInAndExpiryTimeAfterOrderByExpiryTimeAsc(Collection<DonationStatus> statuses,
                                                                       LocalDateTime now);

    List<Donation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    List<Donation> findAllByOrderByCreatedAtDesc();

    List<Donation> findByStatusOrderByCreatedAtDesc(DonationStatus status);

    /** Row lock: two NGOs / the donor cannot change the same donation at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Donation d where d.id = :id")
    Optional<Donation> findByIdForUpdate(@Param("id") Long id);

    long countByStatus(DonationStatus status);

    @Query("select coalesce(sum(d.quantity), 0L) from Donation d")
    Long totalQuantity();

    @Query("select coalesce(sum(d.quantity), 0L) from Donation d where d.status = :status")
    Long quantityByStatus(@Param("status") DonationStatus status);

    @Query("select count(d) from Donation d where d.status in :statuses and d.expiryTime <= :now")
    long countExpiredUnclaimed(@Param("statuses") Collection<DonationStatus> statuses, @Param("now") LocalDateTime now);

    @Query("select new com.lnct.food.dto.LeaderboardEntry(d.donor.name, sum(d.quantity), count(d)) "
            + "from Donation d where d.status = com.lnct.food.model.DonationStatus.COLLECTED "
            + "group by d.donor.id, d.donor.name order by sum(d.quantity) desc")
    List<LeaderboardEntry> topDonors(Pageable pageable);

    @Query("select new com.lnct.food.dto.LeaderboardEntry(d.acceptedNgo.name, sum(d.quantity), count(d)) "
            + "from Donation d where d.status = com.lnct.food.model.DonationStatus.COLLECTED "
            + "group by d.acceptedNgo.id, d.acceptedNgo.name order by sum(d.quantity) desc")
    List<LeaderboardEntry> topNgos(Pageable pageable);
}
