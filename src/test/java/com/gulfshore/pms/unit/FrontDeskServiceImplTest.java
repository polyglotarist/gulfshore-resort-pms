package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.response.CheckInResponse;
import com.gulfshore.pms.dto.response.FrontDeskBoardResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.event.GuestCheckedOutEvent;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.RoomUnavailableException;
import com.gulfshore.pms.integration.KeyCardService;
import com.gulfshore.pms.mapper.ReservationMapper;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.impl.FrontDeskServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FrontDeskServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 1);

    @Mock ReservationRepository reservationRepository;
    @Mock RoomRepository roomRepository;
    @Mock FolioService folioService;
    @Mock KeyCardService keyCardService;
    @Mock ApplicationEventPublisher events;
    FrontDeskServiceImpl service;

    Room room;
    Reservation res;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(14, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new FrontDeskServiceImpl(reservationRepository, roomRepository, folioService, keyCardService,
                Mappers.getMapper(ReservationMapper.class), events, clock);

        Guest guest = new Guest();
        guest.setFirstName("Amelia");
        guest.setLastName("Hart");
        room = new Room();
        room.setId(101L);
        room.setNumber("101");
        room.setStatus(RoomStatus.VACANT_CLEAN);
        res = new Reservation();
        res.setId(5L);
        res.setGuest(guest);
        res.setRoom(room);
        res.setCheckIn(TODAY);
        res.setCheckOut(TODAY.plusDays(2));
        res.setAdults(2);
        res.setChildren(0);
        res.setStatus(ReservationStatus.CONFIRMED);
        res.setTotalAmount(new BigDecimal("778.00"));
        // lenient: the board tests don't look a reservation up by id
        lenient().when(reservationRepository.findById(5L)).thenReturn(Optional.of(res));
    }

    @Test
    void checkIn_cleanRoom_occupiesRoomPostsStayAndIssuesKey() {
        when(keyCardService.issueKey("101", TODAY.plusDays(2))).thenReturn("KEY-101-123456");

        CheckInResponse response = service.checkIn(5L);

        assertThat(response.reservation().status()).isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(response.keyCardCode()).isEqualTo("KEY-101-123456");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.OCCUPIED);
        verify(folioService).postCharge(eq(5L), eq(ChargeOutlet.ROOM), anyString(), eq(new BigDecimal("778.00")));
    }

    @Test
    void checkIn_dirtyRoom_isRejected() {
        room.setStatus(RoomStatus.VACANT_DIRTY);

        assertThatThrownBy(() -> service.checkIn(5L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not ready");
    }

    @Test
    void checkIn_beforeArrivalDate_isRejected() {
        res.setCheckIn(TODAY.plusDays(1));

        assertThatThrownBy(() -> service.checkIn(5L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void checkIn_onOrAfterDepartureDate_isRejected() {
        res.setCheckIn(TODAY.minusDays(3));
        res.setCheckOut(TODAY);

        assertThatThrownBy(() -> service.checkIn(5L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ended");
    }

    @Test
    void checkIn_whenCancelled_isRejected() {
        res.setStatus(ReservationStatus.CANCELLED);

        assertThatThrownBy(() -> service.checkIn(5L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void checkOut_withUnpaidBalance_isRejected() {
        res.setStatus(ReservationStatus.CHECKED_IN);
        when(folioService.balanceOf(5L)).thenReturn(new BigDecimal("12.50"));

        assertThatThrownBy(() -> service.checkOut(5L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("unpaid balance");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void checkOut_paid_marksRoomDirtyAndPublishesEvent() {
        res.setStatus(ReservationStatus.CHECKED_IN);
        room.setStatus(RoomStatus.OCCUPIED);
        when(folioService.balanceOf(5L)).thenReturn(BigDecimal.ZERO);

        ReservationResponse response = service.checkOut(5L);

        assertThat(response.status()).isEqualTo(ReservationStatus.CHECKED_OUT);
        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_DIRTY);
        verify(folioService).settle(5L);
        verify(events).publishEvent(new GuestCheckedOutEvent(5L, 101L));
    }

    @Test
    void checkOut_whenNotCheckedIn_isRejected() {
        assertThatThrownBy(() -> service.checkOut(5L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void changeRoom_whenCheckedIn_swapsRoomStatuses() {
        res.setStatus(ReservationStatus.CHECKED_IN);
        room.setStatus(RoomStatus.OCCUPIED);
        Room suite = room(113L, "113", RoomStatus.VACANT_CLEAN, 3);
        when(roomRepository.findByIdForUpdate(113L)).thenReturn(Optional.of(suite));
        when(reservationRepository.existsOverlappingExcluding(any(), any(), any(), any(), any())).thenReturn(false);

        ReservationResponse response = service.changeRoom(5L, 113L);

        assertThat(response.roomNumber()).isEqualTo("113");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_DIRTY);
        assertThat(suite.getStatus()).isEqualTo(RoomStatus.OCCUPIED);
    }

    @Test
    void changeRoom_toBookedRoom_isRejected() {
        Room other = room(103L, "103", RoomStatus.VACANT_CLEAN, 2);
        when(roomRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(other));
        when(reservationRepository.existsOverlappingExcluding(any(), any(), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.changeRoom(5L, 103L)).isInstanceOf(RoomUnavailableException.class);
    }

    @Test
    void changeRoom_toOutOfOrderRoom_isRejected() {
        Room broken = room(105L, "105", RoomStatus.OUT_OF_ORDER, 2);
        when(roomRepository.findByIdForUpdate(105L)).thenReturn(Optional.of(broken));

        assertThatThrownBy(() -> service.changeRoom(5L, 105L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("out of order");
    }

    @Test
    void changeRoom_toRoomTooSmallForTheParty_isRejected() {
        res.setChildren(1);
        Room king = room(103L, "103", RoomStatus.VACANT_CLEAN, 2);
        when(roomRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(king));

        assertThatThrownBy(() -> service.changeRoom(5L, 103L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("sleeps at most 2");
        assertThat(res.getRoom()).isSameAs(room);
    }

    private Room room(Long id, String number, RoomStatus status, int maxOccupancy) {
        RoomType type = new RoomType();
        type.setMaxOccupancy(maxOccupancy);
        Room r = new Room();
        r.setId(id);
        r.setNumber(number);
        r.setStatus(status);
        r.setRoomType(type);
        return r;
    }

    @Test
    void changeRoom_whenCancelled_isRejected() {
        res.setStatus(ReservationStatus.CANCELLED);

        assertThatThrownBy(() -> service.changeRoom(5L, 113L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only confirmed or checked-in");
    }

    @Test
    void changeRoom_whenCheckedIn_toADirtyRoom_isRejected() {
        res.setStatus(ReservationStatus.CHECKED_IN);
        room.setStatus(RoomStatus.OCCUPIED);
        Room dirty = room(113L, "113", RoomStatus.VACANT_DIRTY, 3);
        when(roomRepository.findByIdForUpdate(113L)).thenReturn(Optional.of(dirty));
        when(reservationRepository.existsOverlappingExcluding(any(), any(), any(), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.changeRoom(5L, 113L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not ready");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.OCCUPIED);
    }

    @Test
    void changeRoom_beforeArrival_movesWithoutTouchingRoomStatuses() {
        Room suite = room(113L, "113", RoomStatus.VACANT_DIRTY, 3);
        when(roomRepository.findByIdForUpdate(113L)).thenReturn(Optional.of(suite));
        when(reservationRepository.existsOverlappingExcluding(any(), any(), any(), any(), any())).thenReturn(false);

        assertThat(service.changeRoom(5L, 113L).roomNumber()).isEqualTo("113");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_CLEAN);
        assertThat(suite.getStatus()).isEqualTo(RoomStatus.VACANT_DIRTY);
    }

    @Test
    void board_withoutDate_isTodayAndListsArrivalsDeparturesAndInHouse() {
        Reservation staying = new Reservation();
        staying.setId(6L);
        staying.setGuest(res.getGuest());
        Room occupied = new Room();
        occupied.setNumber("204");
        occupied.setStatus(RoomStatus.OCCUPIED);
        staying.setRoom(occupied);
        staying.setStatus(ReservationStatus.CHECKED_IN);
        when(reservationRepository.findByStatusAndCheckInLessThanEqualAndCheckOutGreaterThanOrderByRoomNumberAsc(
                ReservationStatus.CONFIRMED, TODAY, TODAY)).thenReturn(List.of(res));
        when(reservationRepository.findByStatusAndCheckOutLessThanEqualOrderByRoomNumberAsc(
                ReservationStatus.CHECKED_IN, TODAY)).thenReturn(List.of());
        when(reservationRepository.findByStatusAndCheckOutGreaterThanOrderByRoomNumberAsc(
                ReservationStatus.CHECKED_IN, TODAY)).thenReturn(List.of(staying));

        FrontDeskBoardResponse board = service.board(null);

        assertThat(board.date()).isEqualTo(TODAY);
        assertThat(board.arrivals()).singleElement().satisfies(e -> {
            assertThat(e.reservation().id()).isEqualTo(5L);
            assertThat(e.roomStatus()).isEqualTo(RoomStatus.VACANT_CLEAN);
        });
        assertThat(board.departures()).isEmpty();
        assertThat(board.inHouse()).singleElement().satisfies(e -> {
            assertThat(e.reservation().roomNumber()).isEqualTo("204");
            assertThat(e.roomStatus()).isEqualTo(RoomStatus.OCCUPIED);
        });
    }

    @Test
    void board_forAGivenDate_usesThatDate() {
        LocalDate day = TODAY.plusDays(3);

        assertThat(service.board(day).date()).isEqualTo(day);
        verify(reservationRepository).findByStatusAndCheckOutLessThanEqualOrderByRoomNumberAsc(ReservationStatus.CHECKED_IN, day);
    }
}
