package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.gulfshore.pms.config.demo.DemoClock;
import com.gulfshore.pms.config.demo.DemoDataSeeder;
import com.gulfshore.pms.dto.response.FrontDeskBoardResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.enums.OrderStatus;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.GuestPortalService;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.FrontDeskService;
import com.gulfshore.pms.service.GuestService;
import com.gulfshore.pms.service.HousekeepingService;
import com.gulfshore.pms.service.ReservationService;
import com.gulfshore.pms.service.StaffService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The local demo data, seeded at startup through the real services into this test's own database. */
@SpringBootTest(properties = "app.demo-data=true")
@Import(TestcontainersConfiguration.class)
class DemoDataIT {

    @Autowired DemoDataSeeder seeder;
    @Autowired Clock clock;
    @Autowired GuestRepository guestRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired GuestService guestService;
    @Autowired ReservationService reservationService;
    @Autowired FrontDeskService frontDeskService;
    @Autowired FolioService folioService;
    @Autowired HousekeepingService housekeepingService;
    @Autowired DiningService diningService;
    @Autowired StaffService staffService;
    @Autowired GuestPortalService portalService;

    private final LocalDate today = LocalDate.now();

    @Test
    void frontDesk_hasArrivalsDeparturesAndGuestsInHouse() {
        FrontDeskBoardResponse board = frontDeskService.board(null);

        assertThat(board.arrivals()).extracting(e -> e.reservation().guestName()).containsExactlyInAnyOrder("Daniel Kim", "Claire Dubois");
        assertThat(board.departures()).extracting(e -> e.reservation().guestName()).containsExactlyInAnyOrder("Priya Raman", "Henrik Lund");
        assertThat(board.inHouse()).extracting(e -> e.reservation().guestName())
                .containsExactlyInAnyOrder("Grace Okafor", "Charles Whitmore", "Sofia Marchetti");
    }

    @Test
    void oneDepartureHasPaid_theOtherStillOwes() {
        assertThat(folioService.balanceOf(stayOf("Raman").id())).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(folioService.balanceOf(stayOf("Lund").id())).isPositive();
    }

    @Test
    void pastStaysAreCheckedOut_andTheirRoomsWereTurnedAround() {
        List<ReservationResponse> hart = stays("Hart");
        assertThat(hart).extracting(ReservationResponse::status)
                .containsExactlyInAnyOrder(ReservationStatus.CHECKED_OUT, ReservationStatus.CONFIRMED);
        assertThat(stayOf("Ortega").status()).isEqualTo(ReservationStatus.CHECKED_OUT);
        assertThat(roomRepository.findById(stayOf("Ortega").roomId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.VACANT_CLEAN);
    }

    @Test
    void cancellations_oneWithAFeeOneFree() {
        ReservationResponse late = stayOf("Grant");
        assertThat(late.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(late.cancellationFee()).isEqualByComparingTo(late.nightlyRate());
        assertThat(stayOf("Fitzgerald").cancellationFee()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void housekeepingKitchenAndRoster_haveWorkToShow() {
        List<TaskResponse> tasks = housekeepingService.getTasks(today, null, Pageable.unpaged()).getContent();
        assertThat(tasks).filteredOn(t -> t.type() == TaskType.STAYOVER).hasSize(5);
        assertThat(tasks).filteredOn(t -> "Housekeeper Tester".equals(t.assignedToName())).hasSizeGreaterThanOrEqualTo(3);
        assertThat(tasks).filteredOn(t -> t.type() == TaskType.MAINTENANCE).singleElement()
                .extracting(TaskResponse::roomNumber).isEqualTo("812");

        assertThat(diningService.getOpenOrders()).extracting(o -> o.status())
                .containsExactlyInAnyOrder(OrderStatus.PLACED, OrderStatus.PREPARING);
        assertThat(diningService.getTables(today)).hasSize(3);

        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        assertThat(staffService.getRoster(monday, monday.plusDays(6))).hasSize(14 * 5);
    }

    @Test
    void ameliaCanSignInToTheBookingSite_andSeesOnlyHerOwnStays() {
        assertThat(portalService.myReservations("amelia.hart@example.com")).extracting(ReservationResponse::status)
                .containsExactly(ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_OUT);
        assertThat(portalService.profile("sofia.marchetti@example.com").lastName()).isEqualTo("Marchetti");
    }

    @Test
    void theClockIsBackToNow_andASecondRunAddsNothing() {
        assertThat(clock).isInstanceOf(DemoClock.class);
        assertThat(LocalDate.now(clock)).isEqualTo(today);

        long guests = guestRepository.count();
        seeder.run();
        assertThat(guestRepository.count()).isEqualTo(guests);
    }

    private List<ReservationResponse> stays(String lastName) {
        Long guestId = guestService.search(lastName, Pageable.unpaged()).getContent().getFirst().id();
        return reservationService.getByGuest(guestId, Pageable.unpaged()).getContent();
    }

    private ReservationResponse stayOf(String lastName) {
        return stays(lastName).getFirst();
    }
}
