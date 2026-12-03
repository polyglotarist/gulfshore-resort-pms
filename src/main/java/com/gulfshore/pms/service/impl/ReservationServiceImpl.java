package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.dto.response.RoomResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.exception.RoomUnavailableException;
import com.gulfshore.pms.mapper.ReservationMapper;
import com.gulfshore.pms.mapper.RoomMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.ReservationService;
import com.gulfshore.pms.util.ConfirmationCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    static final Duration CANCELLATION_WINDOW = Duration.ofHours(48);

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final GuestRepository guestRepository;
    private final ReservationMapper reservationMapper;
    private final RoomMapper roomMapper;
    private final FolioService folioService;
    private final Clock clock;

    @Override
    public List<RoomResponse> searchAvailability(Long roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        validateDates(checkIn, checkOut);
        return roomRepository.findAvailable(roomTypeId, checkIn, checkOut,
                        RoomStatus.OUT_OF_ORDER, ReservationStatus.ACTIVE)
                .stream().map(roomMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public ReservationResponse create(CreateReservationRequest req) {
        validateDates(req.checkIn(), req.checkOut());
        Guest guest = guestRepository.findById(req.guestId())
                .orElseThrow(() -> new ResourceNotFoundException("Guest", req.guestId()));
        RoomType type = roomTypeRepository.findById(req.roomTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Room type", req.roomTypeId()));
        if (req.adults() + req.children() > type.getMaxOccupancy()) {
            throw new BusinessRuleException(type.getName() + " sleeps at most " + type.getMaxOccupancy());
        }

        List<Room> candidates = roomRepository.findAvailable(type.getId(), req.checkIn(), req.checkOut(),
                RoomStatus.OUT_OF_ORDER, ReservationStatus.ACTIVE);

        for (Room candidate : candidates) {
            Room room = roomRepository.findByIdForUpdate(candidate.getId()).orElseThrow();
            if (reservationRepository.existsOverlapping(room.getId(), req.checkIn(), req.checkOut(),
                    ReservationStatus.ACTIVE)) {
                log.warn("Room {} was taken while booking; trying the next one", room.getNumber());
                continue;
            }
            Reservation saved = reservationRepository.save(newReservation(req, guest, room, type));
            folioService.openFor(saved);
            log.info("Reservation {} created: room {}, {} nights", saved.getConfirmationCode(),
                    room.getNumber(), saved.nights());
            return reservationMapper.toResponse(saved);
        }
        throw new RoomUnavailableException("No " + type.getName() + " is available for these dates");
    }

    @Override
    public ReservationResponse getById(Long id) {
        return reservationMapper.toResponse(findReservation(id));
    }

    @Override
    public Page<ReservationResponse> getByGuest(Long guestId, Pageable pageable) {
        return reservationRepository.findByGuestId(guestId, pageable).map(reservationMapper::toResponse);
    }

    @Override
    @Transactional
    public ReservationResponse cancel(Long id) {
        Reservation reservation = findReservation(id);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessRuleException("Only confirmed reservations can be cancelled");
        }
        Instant now = clock.instant();
        Instant freeUntil = reservation.getCheckIn().atStartOfDay(clock.getZone())
                .toInstant().minus(CANCELLATION_WINDOW);
        boolean chargeable = now.isAfter(freeUntil) || !reservation.getRatePlan().isRefundable();

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservation.setCancellationFee(chargeable ? reservation.getNightlyRate() : BigDecimal.ZERO);
        if (reservation.getCancellationFee().signum() > 0) {
            folioService.postCharge(reservation.getId(), ChargeOutlet.PENALTY,
                    "Late cancellation fee", reservation.getCancellationFee());
        }
        log.info("Reservation {} cancelled, fee {}", reservation.getConfirmationCode(),
                reservation.getCancellationFee());
        return reservationMapper.toResponse(reservation);
    }

    private Reservation newReservation(CreateReservationRequest req, Guest guest, Room room, RoomType type) {
        BigDecimal nightly = type.getBaseRate().multiply(req.ratePlan().getMultiplier())
                .setScale(2, RoundingMode.HALF_UP);
        Reservation r = new Reservation();
        r.setConfirmationCode(ConfirmationCodes.next());
        r.setGuest(guest);
        r.setRoom(room);
        r.setCheckIn(req.checkIn());
        r.setCheckOut(req.checkOut());
        r.setAdults(req.adults());
        r.setChildren(req.children());
        r.setRatePlan(req.ratePlan());
        r.setStatus(ReservationStatus.CONFIRMED);
        r.setNightlyRate(nightly);
        r.setTotalAmount(nightly.multiply(BigDecimal.valueOf(r.nights())));
        return r;
    }

    private void validateDates(LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new BusinessRuleException("Check-out must be after check-in");
        }
        if (checkIn.isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("Check-in cannot be in the past");
        }
    }

    private Reservation findReservation(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", id));
    }
}
