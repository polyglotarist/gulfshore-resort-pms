package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.response.CheckInResponse;
import com.gulfshore.pms.dto.response.FrontDeskBoardResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.event.GuestCheckedOutEvent;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.exception.RoomUnavailableException;
import com.gulfshore.pms.integration.KeyCardService;
import com.gulfshore.pms.mapper.ReservationMapper;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.FrontDeskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FrontDeskServiceImpl implements FrontDeskService {

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final FolioService folioService;
    private final KeyCardService keyCardService;
    private final ReservationMapper reservationMapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    public CheckInResponse checkIn(Long reservationId) {
        Reservation res = find(reservationId);
        if (res.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessRuleException("Only confirmed reservations can check in");
        }
        LocalDate today = LocalDate.now(clock);
        if (today.isBefore(res.getCheckIn())) {
            throw new BusinessRuleException("Check-in opens on " + res.getCheckIn());
        }
        if (!today.isBefore(res.getCheckOut())) {
            throw new BusinessRuleException("This stay ended on " + res.getCheckOut());
        }
        Room room = res.getRoom();
        if (room.getStatus() != RoomStatus.VACANT_CLEAN) {
            throw new BusinessRuleException("Room " + room.getNumber() + " is not ready (" + room.getStatus() + ")");
        }

        res.setStatus(ReservationStatus.CHECKED_IN);
        room.setStatus(RoomStatus.OCCUPIED);
        folioService.postCharge(res.getId(), ChargeOutlet.ROOM,
                "Room " + room.getNumber() + ", " + res.nights() + " nights", res.getTotalAmount());
        String key = keyCardService.issueKey(room.getNumber(), res.getCheckOut());

        log.info("Reservation {} checked in to room {}", res.getConfirmationCode(), room.getNumber());
        return new CheckInResponse(reservationMapper.toResponse(res), key);
    }

    @Override
    public ReservationResponse checkOut(Long reservationId) {
        Reservation res = find(reservationId);
        if (res.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new BusinessRuleException("Only checked-in reservations can check out");
        }
        BigDecimal balance = folioService.balanceOf(res.getId());
        if (balance.signum() > 0) {
            throw new BusinessRuleException("Folio has an unpaid balance of " + balance);
        }

        res.setStatus(ReservationStatus.CHECKED_OUT);
        res.getRoom().setStatus(RoomStatus.VACANT_DIRTY);
        folioService.settle(res.getId());
        events.publishEvent(new GuestCheckedOutEvent(res.getId(), res.getRoom().getId()));

        log.info("Reservation {} checked out of room {}", res.getConfirmationCode(), res.getRoom().getNumber());
        return reservationMapper.toResponse(res);
    }

    @Override
    public ReservationResponse changeRoom(Long reservationId, Long newRoomId) {
        Reservation res = find(reservationId);
        if (!ReservationStatus.ACTIVE.contains(res.getStatus())) {
            throw new BusinessRuleException("Only confirmed or checked-in reservations can change room");
        }
        Room newRoom = roomRepository.findByIdForUpdate(newRoomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room", newRoomId));
        if (newRoom.getStatus() == RoomStatus.OUT_OF_ORDER) {
            throw new BusinessRuleException("Room " + newRoom.getNumber() + " is out of order");
        }
        int party = res.getAdults() + res.getChildren();
        if (party > newRoom.getRoomType().getMaxOccupancy()) {
            throw new BusinessRuleException("Room " + newRoom.getNumber() + " sleeps at most "
                    + newRoom.getRoomType().getMaxOccupancy() + ", but the party is " + party);
        }
        if (reservationRepository.existsOverlappingExcluding(newRoomId, res.getCheckIn(), res.getCheckOut(),
                ReservationStatus.ACTIVE, res.getId())) {
            throw new RoomUnavailableException("Room " + newRoom.getNumber() + " is booked for these dates");
        }

        Room oldRoom = res.getRoom();
        if (res.getStatus() == ReservationStatus.CHECKED_IN) {
            if (newRoom.getStatus() != RoomStatus.VACANT_CLEAN) {
                throw new BusinessRuleException("Room " + newRoom.getNumber() + " is not ready");
            }
            oldRoom.setStatus(RoomStatus.VACANT_DIRTY);
            newRoom.setStatus(RoomStatus.OCCUPIED);
        }
        res.setRoom(newRoom);
        log.info("Reservation {} moved from room {} to {}", res.getConfirmationCode(),
                oldRoom.getNumber(), newRoom.getNumber());
        return reservationMapper.toResponse(res);
    }

    @Override
    @Transactional(readOnly = true)
    public FrontDeskBoardResponse board(LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        return new FrontDeskBoardResponse(day,
                entries(reservationRepository.findByStatusAndCheckInLessThanEqualAndCheckOutGreaterThanOrderByRoomNumberAsc(
                        ReservationStatus.CONFIRMED, day, day)),
                entries(reservationRepository.findByStatusAndCheckOutLessThanEqualOrderByRoomNumberAsc(
                        ReservationStatus.CHECKED_IN, day)),
                entries(reservationRepository.findByStatusAndCheckOutGreaterThanOrderByRoomNumberAsc(
                        ReservationStatus.CHECKED_IN, day)));
    }

    private List<FrontDeskBoardResponse.Entry> entries(List<Reservation> reservations) {
        return reservations.stream()
                .map(r -> new FrontDeskBoardResponse.Entry(reservationMapper.toResponse(r), r.getRoom().getStatus()))
                .toList();
    }

    private Reservation find(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", id));
    }
}
