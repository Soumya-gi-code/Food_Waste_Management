package com.lnct.food.service;

import com.lnct.food.dto.*;
import com.lnct.food.exception.BadRequestException;
import com.lnct.food.exception.ConflictException;
import com.lnct.food.exception.ForbiddenException;
import com.lnct.food.exception.ResourceNotFoundException;
import com.lnct.food.model.*;
import com.lnct.food.realtime.EventBroadcaster;
import com.lnct.food.security.Role;
import com.lnct.food.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Donation life cycle:
 * <pre>
 *   AVAILABLE --(NGO requests)--> REQUESTED --(donor accepts)--> ACCEPTED --(donor confirms pickup)--> COLLECTED
 *        ^                            |
 *        +------ donor rejects -------+   (back to AVAILABLE when no pending request is left)
 * </pre>
 */
@Service
public class DonationService {

    private static final Set<DonationStatus> OPEN = EnumSet.of(DonationStatus.AVAILABLE, DonationStatus.REQUESTED);

    private final DonationRepository donationRepository;
    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final CollectionRequestRepository requestRepository;
    private final EventBroadcaster events;

    @Autowired
    public DonationService(DonationRepository donationRepository, DonorRepository donorRepository,
                           NgoRepository ngoRepository, CollectionRequestRepository requestRepository,
                           EventBroadcaster events) {
        this.donationRepository = donationRepository;
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.requestRepository = requestRepository;
        this.events = events;
    }

    // ------------------------------------------------------------------ create / read

    @Transactional
    public DonationResponse create(Long donorId, DonationRequest r) {
        Donor donor = donorRepository.findById(donorId)
                .orElseThrow(() -> new ResourceNotFoundException("Donor " + donorId + " not found"));
        if (!r.expiryTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Expiry time must be in the future");
        }
        Donation d = new Donation();
        d.setDonor(donor);
        d.setFoodType(r.foodType().trim());
        d.setDescription(r.description() == null ? null : r.description().trim());
        d.setQuantity(r.quantity());
        d.setPickupLocation(r.pickupLocation().trim());
        d.setExpiryTime(r.expiryTime());
        d.setStatus(DonationStatus.AVAILABLE);
        d.setCreatedAt(LocalDateTime.now());
        Donation saved = donationRepository.save(d);
        events.change("DONATION_POSTED", saved.getId());
        events.notifyRole(Role.NGO, "New food available: " + saved.getQuantity() + " servings of "
                + saved.getFoodType() + " from " + donor.getName());
        return toResponse(saved);
    }

    /** Open donations (AVAILABLE or already REQUESTED by someone else) that have not expired. */
    @Transactional(readOnly = true)
    public List<DonationResponse> available() {
        return donationRepository.findByStatusInAndExpiryTimeAfterOrderByExpiryTimeAsc(OPEN, LocalDateTime.now())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<DonationResponse> findAll(DonationStatus status) {
        List<Donation> list = status == null ? donationRepository.findAllByOrderByCreatedAtDesc()
                : donationRepository.findByStatusOrderByCreatedAtDesc(status);
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DonationResponse getById(Long id) {
        return toResponse(load(id));
    }

    @Transactional(readOnly = true)
    public List<DonationResponse> byDonor(Long donorId) {
        if (!donorRepository.existsById(donorId)) {
            throw new ResourceNotFoundException("Donor " + donorId + " not found");
        }
        return donationRepository.findByDonorIdOrderByCreatedAtDesc(donorId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> requestsForDonation(Long donationId, Long donorId) {
        assertOwner(load(donationId), donorId);
        return requestRepository.findByDonationIdOrderByRequestedAtAsc(donationId).stream()
                .map(RequestResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> requestsByNgo(Long ngoId) {
        if (!ngoRepository.existsById(ngoId)) {
            throw new ResourceNotFoundException("NGO " + ngoId + " not found");
        }
        return requestRepository.findByNgoIdOrderByRequestedAtDesc(ngoId).stream().map(RequestResponse::from).toList();
    }

    // ------------------------------------------------------------------ NGO asks for food

    @Transactional
    public RequestResponse requestCollection(Long donationId, Long ngoId, RequestCreate r) {
        Ngo ngo = ngoRepository.findById(ngoId)
                .orElseThrow(() -> new ResourceNotFoundException("NGO " + ngoId + " not found"));
        Donation donation = lock(donationId);

        if (!OPEN.contains(donation.getStatus())) {
            throw new ConflictException("Donation " + donationId + " is " + donation.getStatus()
                    + " and no longer open for requests");
        }
        assertNotExpired(donation);
        if (requestRepository.existsByDonationIdAndNgoIdAndStatus(donationId, ngo.getId(), RequestStatus.PENDING)) {
            throw new ConflictException("Your NGO already has a pending request for this donation");
        }

        CollectionRequest req = new CollectionRequest();
        req.setDonation(donation);
        req.setNgo(ngo);
        req.setStatus(RequestStatus.PENDING);
        req.setMessage(r.message() == null ? null : r.message().trim());
        req.setRequestedAt(LocalDateTime.now());
        requestRepository.save(req);

        donation.setStatus(DonationStatus.REQUESTED);
        donationRepository.save(donation);
        events.change("REQUEST_CREATED", donationId);
        events.notifyUser(Role.DONOR, donation.getDonor().getId(),
                ngo.getName() + " requested your " + donation.getFoodType());
        return RequestResponse.from(req);
    }

    // ------------------------------------------------------------------ donor responds

    /** Generic status update used by PUT /api/donations/{id}/status. */
    @Transactional
    public DonationResponse updateStatus(Long donationId, Long donorId, StatusUpdateRequest r) {
        Donation donation = lock(donationId);
        assertOwner(donation, donorId);
        switch (r.status()) {
            case ACCEPTED -> accept(donation, r.requestId());
            case AVAILABLE -> reject(donation, r.requestId());
            case COLLECTED -> collect(donation);
            case REQUESTED -> throw new BadRequestException(
                    "REQUESTED is set automatically when an NGO requests the donation (POST /api/donations/{id}/request)");
        }
        return toResponse(donation);
    }

    @Transactional
    public DonationResponse acceptRequest(Long requestId, Long donorId) {
        CollectionRequest req = loadRequest(requestId);
        Donation donation = lock(req.getDonation().getId());
        assertOwner(donation, donorId);
        accept(donation, requestId);
        return toResponse(donation);
    }

    @Transactional
    public DonationResponse rejectRequest(Long requestId, Long donorId) {
        CollectionRequest req = loadRequest(requestId);
        Donation donation = lock(req.getDonation().getId());
        assertOwner(donation, donorId);
        reject(donation, requestId);
        return toResponse(donation);
    }

    private void accept(Donation donation, Long requestId) {
        if (donation.getStatus() != DonationStatus.REQUESTED) {
            throw new ConflictException("Only a REQUESTED donation can be accepted (current status: "
                    + donation.getStatus() + ")");
        }
        assertNotExpired(donation);
        CollectionRequest chosen = pickPending(donation, requestId, "accept");

        LocalDateTime now = LocalDateTime.now();
        for (CollectionRequest other : requestRepository.findByDonationIdAndStatus(donation.getId(), RequestStatus.PENDING)) {
            boolean isChosen = other.getId().equals(chosen.getId());
            other.setStatus(isChosen ? RequestStatus.ACCEPTED : RequestStatus.REJECTED);
            other.setRespondedAt(now);
            requestRepository.save(other);
            events.notifyUser(Role.NGO, other.getNgo().getId(), isChosen
                    ? donation.getDonor().getName() + " accepted your request for " + donation.getFoodType()
                      + " - you can now see their phone number"
                    : "Your request for " + donation.getFoodType() + " was not accepted (another NGO was chosen)");
        }
        donation.setStatus(DonationStatus.ACCEPTED);
        donation.setAcceptedNgo(chosen.getNgo());
        donationRepository.save(donation);
        events.change("REQUEST_ACCEPTED", donation.getId());
    }

    private void reject(Donation donation, Long requestId) {
        if (donation.getStatus() != DonationStatus.REQUESTED) {
            throw new ConflictException("Only a REQUESTED donation has requests to reject (current status: "
                    + donation.getStatus() + ")");
        }
        List<CollectionRequest> pending = requestRepository.findByDonationIdAndStatus(donation.getId(), RequestStatus.PENDING);
        List<CollectionRequest> toReject = requestId == null ? pending
                : List.of(pickPending(donation, requestId, "reject"));
        LocalDateTime now = LocalDateTime.now();
        for (CollectionRequest r : toReject) {
            r.setStatus(RequestStatus.REJECTED);
            r.setRespondedAt(now);
            requestRepository.save(r);
            events.notifyUser(Role.NGO, r.getNgo().getId(),
                    donation.getDonor().getName() + " rejected your request for " + donation.getFoodType());
        }
        if (requestRepository.findByDonationIdAndStatus(donation.getId(), RequestStatus.PENDING).isEmpty()) {
            donation.setStatus(DonationStatus.AVAILABLE);   // nobody waiting any more: open again for other NGOs
            donationRepository.save(donation);
        }
        events.change("REQUEST_REJECTED", donation.getId());
    }

    private void collect(Donation donation) {
        if (donation.getStatus() != DonationStatus.ACCEPTED) {
            throw new ConflictException("Only an ACCEPTED donation can be marked COLLECTED (current status: "
                    + donation.getStatus() + ")");
        }
        donation.setStatus(DonationStatus.COLLECTED);
        donation.setCollectedAt(LocalDateTime.now());
        donationRepository.save(donation);
        events.change("DONATION_COLLECTED", donation.getId());
        events.notifyUser(Role.NGO, donation.getAcceptedNgo().getId(),
                "Pickup confirmed for " + donation.getFoodType() + " - thank you for collecting it!");
    }

    // ------------------------------------------------------------------ statistics

    @Transactional(readOnly = true)
    public StatisticsResponse statistics() {
        return new StatisticsResponse(
                donationRepository.count(),
                donationRepository.totalQuantity(),
                donationRepository.countByStatus(DonationStatus.AVAILABLE),
                donationRepository.countByStatus(DonationStatus.REQUESTED),
                donationRepository.countByStatus(DonationStatus.ACCEPTED),
                donationRepository.countByStatus(DonationStatus.COLLECTED),
                donationRepository.quantityByStatus(DonationStatus.COLLECTED),
                donationRepository.countExpiredUnclaimed(OPEN, LocalDateTime.now()),
                donorRepository.count(),
                ngoRepository.count());
    }

    /** Top 5 donors and top 5 NGOs by servings that were really collected. */
    @Transactional(readOnly = true)
    public LeaderboardResponse leaderboard() {
        return new LeaderboardResponse(
                donationRepository.topDonors(PageRequest.of(0, 5)),
                donationRepository.topNgos(PageRequest.of(0, 5)));
    }

    // ------------------------------------------------------------------ helpers

    private Donation load(Long id) {
        return donationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Donation " + id + " not found"));
    }

    private Donation lock(Long id) {
        return donationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Donation " + id + " not found"));
    }

    private CollectionRequest loadRequest(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Collection request " + id + " not found"));
    }

    private void assertOwner(Donation donation, Long donorId) {
        if (!donation.getDonor().getId().equals(donorId)) {
            throw new ForbiddenException("Only the donor who posted this donation can change it");
        }
    }

    private void assertNotExpired(Donation donation) {
        if (!donation.getExpiryTime().isAfter(LocalDateTime.now())) {
            throw new ConflictException("This donation has expired and can no longer be handed over");
        }
    }

    /** The pending request to act on: the given one, or the only pending one if the caller gave no id. */
    private CollectionRequest pickPending(Donation donation, Long requestId, String verb) {
        List<CollectionRequest> pending = requestRepository.findByDonationIdAndStatus(donation.getId(), RequestStatus.PENDING);
        if (requestId == null) {
            if (pending.size() == 1) {
                return pending.get(0);
            }
            throw new BadRequestException("requestId is required to " + verb + " when there are "
                    + pending.size() + " pending requests");
        }
        return pending.stream().filter(p -> p.getId().equals(requestId)).findFirst()
                .orElseThrow(() -> new BadRequestException("Request " + requestId
                        + " is not a pending request for donation " + donation.getId()));
    }

    private DonationResponse toResponse(Donation d) {
        long pending = requestRepository.findByDonationIdAndStatus(d.getId(), RequestStatus.PENDING).size();
        return DonationResponse.from(d, pending);
    }
}
