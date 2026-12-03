package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.RoomUnavailableException;
import com.gulfshore.pms.mapper.ReservationMapper;
import com.gulfshore.pms.mapper.RoomMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.impl.ReservationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 1);

    @Mock ReservationRepository reservationRepository;
    @Mock RoomRepository roomRepository;
    @Mock RoomTypeRepository roomTypeRepository;
    @Mock GuestRepository guestRepository;
    @Mock FolioService folioService;
    ReservationServiceImpl service;

    private final Guest guest = new Guest();
    private final RoomType gulfViewKing = new RoomType();
    private final Room room101 = new Room();
    private final Room room103 = new Room();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).plusHours(10).toInstant(), ZoneOffset.UTC);
        service = new ReservationServiceImpl(reservationRepository, roomRepository, roomTypeRepository,
                guestRepository, Mappers.getMapper(ReservationMapper.class), Mappers.getMapper(RoomMapper.class), folioService, clock);

        guest.setId(1L);
        guest.setFirstName("Amelia");
        guest.setLastName("Hart");
        gulfViewKing.setId(1L);
        gulfViewKing.setCode("GVK");
        gulfViewKing.setName("Gulf View King");
        gulfViewKing.setMaxOccupancy(2);
        gulfViewKing.setBaseRate(new BigDecimal("389.00"));
        room101.setId(101L);
        room101.setNumber("101");
        room101.setRoomType(gulfViewKing);
        room103.setId(103L);
        room103.setNumber("103");
        room103.setRoomType(gulfViewKing);
    }

    private CreateReservationRequest request(int adults, RatePlan plan) {
        return new CreateReservationRequest(1L, 1L, TODAY.plusDays(10), TODAY.plusDays(13), adults, 0, plan);
    }

    private void stubGuestAndType() {
        when(guestRepository.findById(1L)).thenReturn(Optional.of(guest));
        when(roomTypeRepository.findById(1L)).thenReturn(Optional.of(gulfViewKing));
    }

    @Test
    void create_whenRoomFree_booksThreeNightsAtPlanRate() {
        stubGuestAndType();
        when(roomRepository.findAvailable(any(), any(), any(), any(), any())).thenReturn(List.of(room101));
        when(roomRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(room101));
        when(reservationRepository.existsOverlapping(any(), any(), any(), any())).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = service.create(request(2, RatePlan.NON_REFUNDABLE));

        assertThat(response.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(response.nightlyRate()).isEqualByComparingTo("350.10");
        assertThat(response.totalAmount()).isEqualByComparingTo("1050.30");
        assertThat(response.confirmationCode()).startsWith("GS").hasSize(10);
        assertThat(response.guestName()).isEqualTo("Amelia Hart");
        assertThat(response.roomTypeCode()).isEqualTo("GVK");
        verify(folioService).openFor(any(Reservation.class));
    }

    @Test
    void create_whenFirstRoomTakenMeanwhile_booksTheNextOne() {
        stubGuestAndType();
        when(roomRepository.findAvailable(any(), any(), any(), any(), any())).thenReturn(List.of(room101, room103));
        when(roomRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(room101));
        when(roomRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(room103));
        when(reservationRepository.existsOverlapping(eq(101L), any(), any(), any())).thenReturn(true);
        when(reservationRepository.existsOverlapping(eq(103L), any(), any(), any())).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = service.create(request(2, RatePlan.BEST_AVAILABLE));

        assertThat(response.roomNumber()).isEqualTo("103");
    }

    @Test
    void create_whenRoomTakenMeanwhile_andNoOtherRoom_throws409() {
        stubGuestAndType();
        when(roomRepository.findAvailable(any(), any(), any(), any(), any())).thenReturn(List.of(room101));
        when(roomRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(room101));
        when(reservationRepository.existsOverlapping(any(), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(2, RatePlan.BEST_AVAILABLE)))
                .isInstanceOf(RoomUnavailableException.class);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void create_withTooManyGuests_throws() {
        stubGuestAndType();

        assertThatThrownBy(() -> service.create(request(3, RatePlan.BEST_AVAILABLE)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("sleeps at most 2");
    }

    @Test
    void create_withCheckOutNotAfterCheckIn_throws() {
        CreateReservationRequest bad = new CreateReservationRequest(1L, 1L, TODAY.plusDays(5), TODAY.plusDays(5), 2, 0,
                RatePlan.BEST_AVAILABLE);

        assertThatThrownBy(() -> service.create(bad))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void searchAvailability_withPastCheckIn_throws() {
        assertThatThrownBy(() -> service.searchAvailability(1L, TODAY.minusDays(1), TODAY.plusDays(1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("past");
    }

    @Test
    void searchAvailability_mapsFreeRooms() {
        when(roomRepository.findAvailable(any(), any(), any(), any(), any())).thenReturn(List.of(room101, room103));

        assertThat(service.searchAvailability(1L, TODAY, TODAY.plusDays(2)))
                .extracting("number").containsExactly("101", "103");
    }

    @Test
    void cancel_moreThan48HoursAhead_isFree() {
        Reservation r = confirmed(TODAY.plusDays(10), RatePlan.BEST_AVAILABLE);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(r));

        ReservationResponse response = service.cancel(5L);

        assertThat(response.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(response.cancellationFee()).isEqualByComparingTo("0");
        verify(folioService, never()).postCharge(any(), any(), any(), any());
    }

    @Test
    void cancel_within48Hours_costsOneNight() {
        Reservation r = confirmed(TODAY.plusDays(1), RatePlan.BEST_AVAILABLE);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(r));

        assertThat(service.cancel(5L).cancellationFee()).isEqualByComparingTo("389.00");
        verify(folioService).postCharge(any(), eq(ChargeOutlet.PENALTY), any(), eq(new BigDecimal("389.00")));
    }

    @Test
    void cancel_nonRefundable_alwaysCostsOneNight() {
        Reservation r = confirmed(TODAY.plusDays(30), RatePlan.NON_REFUNDABLE);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(r));

        assertThat(service.cancel(5L).cancellationFee()).isEqualByComparingTo("389.00");
    }

    @Test
    void cancel_whenCheckedIn_throws() {
        Reservation r = confirmed(TODAY, RatePlan.BEST_AVAILABLE);
        r.setStatus(ReservationStatus.CHECKED_IN);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> service.cancel(5L)).isInstanceOf(BusinessRuleException.class);
    }

    private Reservation confirmed(LocalDate checkIn, RatePlan plan) {
        Reservation r = new Reservation();
        r.setGuest(guest);
        r.setRoom(room101);
        r.setCheckIn(checkIn);
        r.setCheckOut(checkIn.plusDays(2));
        r.setRatePlan(plan);
        r.setStatus(ReservationStatus.CONFIRMED);
        r.setNightlyRate(new BigDecimal("389.00"));
        return r;
    }
}
