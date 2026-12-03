package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    boolean existsByNumber(String number);

    @EntityGraph(attributePaths = "roomType")
    Page<Room> findByStatus(RoomStatus status, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "roomType")
    Page<Room> findAll(Pageable pageable);

    List<Room> findByStatus(RoomStatus status);

    @Query("""
        select r from Room r
        where r.roomType.id = :typeId
          and r.status <> :outOfOrder
          and not exists (
              select res.id from Reservation res
              where res.room = r
                and res.status in :statuses
                and res.checkIn < :checkOut
                and res.checkOut > :checkIn)
        order by r.number
        """)
    List<Room> findAvailable(@Param("typeId") Long typeId,
                             @Param("checkIn") LocalDate checkIn,
                             @Param("checkOut") LocalDate checkOut,
                             @Param("outOfOrder") RoomStatus outOfOrder,
                             @Param("statuses") Collection<ReservationStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);
}
