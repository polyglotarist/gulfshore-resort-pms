package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.TableReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TableReservationRepository extends JpaRepository<TableReservation, Long> {

    @Query("select coalesce(sum(t.partySize), 0) from TableReservation t where t.reservedAt = :slot")
    long coversAt(@Param("slot") LocalDateTime slot);

    /** Half-open range [from, to): "to" is the next midnight, which is not included. */
    List<TableReservation> findByReservedAtGreaterThanEqualAndReservedAtLessThanOrderByReservedAtAsc(
            LocalDateTime from, LocalDateTime to);
}
