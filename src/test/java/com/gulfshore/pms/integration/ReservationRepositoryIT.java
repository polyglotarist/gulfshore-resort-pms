package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.gulfshore.pms.config.JpaAuditingConfig;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.util.ConfirmationCodes;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class ReservationRepositoryIT {

    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired GuestRepository guestRepository;

    @Test
    void database_rejectsOverlappingActiveBookings() {
        Guest guest = newGuest();
        Room room = roomRepository.findAll().getFirst();
        LocalDate in = LocalDate.now().plusDays(30);

        reservationRepository.saveAndFlush(booking(guest, room, in, in.plusDays(3)));

        assertThatThrownBy(() -> reservationRepository.saveAndFlush(booking(guest, room, in.plusDays(1), in.plusDays(4))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameDayTurnover_isAllowed() {
        Guest guest = newGuest();
        Room room = roomRepository.findAll().get(1);
        LocalDate in = LocalDate.now().plusDays(40);

        reservationRepository.saveAndFlush(booking(guest, room, in, in.plusDays(2)));
        reservationRepository.saveAndFlush(booking(guest, room, in.plusDays(2), in.plusDays(4)));

        assertThat(reservationRepository.existsOverlapping(room.getId(), in, in.plusDays(4), ReservationStatus.ACTIVE))
                .isTrue();
    }

    @Test
    void findAvailable_leavesOutBookedRooms() {
        Guest guest = newGuest();
        Room room = roomRepository.findAll().get(2);
        Long typeId = room.getRoomType().getId();
        LocalDate in = LocalDate.now().plusDays(50);
        int freeBefore = roomRepository.findAvailable(typeId, in, in.plusDays(2),
                RoomStatus.OUT_OF_ORDER, ReservationStatus.ACTIVE).size();

        reservationRepository.saveAndFlush(booking(guest, room, in, in.plusDays(2)));

        assertThat(roomRepository.findAvailable(typeId, in, in.plusDays(2), RoomStatus.OUT_OF_ORDER, ReservationStatus.ACTIVE))
                .hasSize(freeBefore - 1)
                .noneMatch(r -> r.getId().equals(room.getId()));
    }

    private Guest newGuest() {
        Guest guest = new Guest();
        guest.setFirstName("Test");
        guest.setLastName("Guest");
        guest.setEmail("it-" + System.nanoTime() + "@example.com");
        return guestRepository.save(guest);
    }

    private Reservation booking(Guest guest, Room room, LocalDate in, LocalDate out) {
        Reservation r = new Reservation();
        r.setConfirmationCode(ConfirmationCodes.next());
        r.setGuest(guest);
        r.setRoom(room);
        r.setCheckIn(in);
        r.setCheckOut(out);
        r.setAdults(2);
        r.setChildren(0);
        r.setStatus(ReservationStatus.CONFIRMED);
        r.setRatePlan(RatePlan.BEST_AVAILABLE);
        r.setNightlyRate(new BigDecimal("389.00"));
        r.setTotalAmount(new BigDecimal("1167.00"));
        return r;
    }
}
