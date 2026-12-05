package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.enums.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
        select case when count(res) > 0 then true else false end
        from Reservation res
        where res.room.id = :roomId
          and res.status in :statuses
          and res.checkIn < :checkOut
          and res.checkOut > :checkIn
        """)
    boolean existsOverlapping(@Param("roomId") Long roomId,
                              @Param("checkIn") LocalDate checkIn,
                              @Param("checkOut") LocalDate checkOut,
                              @Param("statuses") Collection<ReservationStatus> statuses);

    @Query("""
        select case when count(res) > 0 then true else false end
        from Reservation res
        where res.room.id = :roomId
          and res.id <> :excludeId
          and res.status in :statuses
          and res.checkIn < :checkOut
          and res.checkOut > :checkIn
        """)
    boolean existsOverlappingExcluding(@Param("roomId") Long roomId,
                                       @Param("checkIn") LocalDate checkIn,
                                       @Param("checkOut") LocalDate checkOut,
                                       @Param("statuses") Collection<ReservationStatus> statuses,
                                       @Param("excludeId") Long excludeId);

    @EntityGraph(attributePaths = {"guest", "room", "room.roomType"})
    Page<Reservation> findByGuestId(Long guestId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"guest", "room", "room.roomType"})
    Optional<Reservation> findById(Long id);

    /** Arrivals: confirmed stays that have started (late arrivals included) and not yet ended. */
    @EntityGraph(attributePaths = {"guest", "room", "room.roomType"})
    List<Reservation> findByStatusAndCheckInLessThanEqualAndCheckOutGreaterThanOrderByRoomNumberAsc(
            ReservationStatus status, LocalDate checkInOnOrBefore, LocalDate checkOutAfter);

    /** Departures: checked-in stays due out on or before the day (overdue ones included). */
    @EntityGraph(attributePaths = {"guest", "room", "room.roomType"})
    List<Reservation> findByStatusAndCheckOutLessThanEqualOrderByRoomNumberAsc(
            ReservationStatus status, LocalDate checkOutOnOrBefore);

    /** In house: checked-in stays that continue past the day. */
    @EntityGraph(attributePaths = {"guest", "room", "room.roomType"})
    List<Reservation> findByStatusAndCheckOutGreaterThanOrderByRoomNumberAsc(
            ReservationStatus status, LocalDate checkOutAfter);

    /** Everyone checked in right now, departing today included. */
    @EntityGraph(attributePaths = {"guest", "room"})
    List<Reservation> findByStatusOrderByRoomNumberAsc(ReservationStatus status);
}
