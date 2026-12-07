package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.RoomServiceOrder;
import com.gulfshore.pms.enums.OrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoomServiceOrderRepository extends JpaRepository<RoomServiceOrder, Long> {

    @EntityGraph(attributePaths = {"reservation", "reservation.room", "lines", "lines.menuItem"})
    List<RoomServiceOrder> findByStatusInOrderByPlacedAtAsc(Collection<OrderStatus> statuses);

    @Override
    @EntityGraph(attributePaths = {"reservation", "reservation.room", "reservation.guest", "lines", "lines.menuItem"})
    Optional<RoomServiceOrder> findById(Long id);

    @EntityGraph(attributePaths = {"reservation", "reservation.room", "lines", "lines.menuItem"})
    List<RoomServiceOrder> findByReservationGuestIdOrderByPlacedAtDesc(Long guestId);
}
