package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.OrderLineRequest;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.TableReservationRequest;
import com.gulfshore.pms.dto.response.InHouseGuestResponse;
import com.gulfshore.pms.dto.response.MenuItemResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.TableReservationResponse;
import com.gulfshore.pms.entity.MenuItem;
import com.gulfshore.pms.entity.OrderLine;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.RoomServiceOrder;
import com.gulfshore.pms.entity.TableReservation;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.OrderStatus;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.DiningMapper;
import com.gulfshore.pms.repository.MenuItemRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomServiceOrderRepository;
import com.gulfshore.pms.repository.TableReservationRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.FolioService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@Transactional(readOnly = true)
public class DiningServiceImpl implements DiningService {

    private final MenuItemRepository menuItemRepository;
    private final RoomServiceOrderRepository orderRepository;
    private final TableReservationRepository tableRepository;
    private final ReservationRepository reservationRepository;
    private final FolioService folioService;
    private final DiningMapper diningMapper;
    private final Clock clock;
    private final int coversPerSlot;

    public DiningServiceImpl(MenuItemRepository menuItemRepository, RoomServiceOrderRepository orderRepository,
                             TableReservationRepository tableRepository, ReservationRepository reservationRepository,
                             FolioService folioService, DiningMapper diningMapper, Clock clock,
                             @Value("${app.dining.covers-per-slot:40}") int coversPerSlot) {
        this.menuItemRepository = menuItemRepository;
        this.orderRepository = orderRepository;
        this.tableRepository = tableRepository;
        this.reservationRepository = reservationRepository;
        this.folioService = folioService;
        this.diningMapper = diningMapper;
        this.clock = clock;
        this.coversPerSlot = coversPerSlot;
    }

    @Override
    public List<MenuItemResponse> getMenu() {
        return menuItemRepository.findByAvailableTrueOrderByCategoryAscNameAsc()
                .stream().map(diningMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        Reservation reservation = reservationRepository.findById(request.reservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", request.reservationId()));
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new BusinessRuleException("Room service is only for checked-in guests");
        }
        RoomServiceOrder order = new RoomServiceOrder();
        order.setReservation(reservation);
        order.setStatus(OrderStatus.PLACED);
        order.setNotes(request.notes());
        order.setPlacedAt(clock.instant());
        for (OrderLineRequest lineRequest : request.lines()) {
            MenuItem item = menuItemRepository.findById(lineRequest.menuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Menu item", lineRequest.menuItemId()));
            if (!item.isAvailable()) {
                throw new BusinessRuleException(item.getName() + " is not available");
            }
            OrderLine line = new OrderLine();
            line.setMenuItem(item);
            line.setQuantity(lineRequest.quantity());
            line.setUnitPrice(item.getPrice());
            order.addLine(line);
        }
        order.setTotal(order.getLines().stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        RoomServiceOrder saved = orderRepository.save(order);
        log.info("Room service order {} placed for room {}, total {}", saved.getId(),
                reservation.getRoom().getNumber(), saved.getTotal());
        return diningMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus next) {
        RoomServiceOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        if (!order.getStatus().canMoveTo(next)) {
            throw new BusinessRuleException("Order " + orderId + " can't go from " + order.getStatus() + " to " + next);
        }
        order.setStatus(next);
        if (next == OrderStatus.DELIVERED) {
            order.setDeliveredAt(clock.instant());
            folioService.postCharge(order.getReservation().getId(), ChargeOutlet.ROOM_SERVICE,
                    "Room service order #" + order.getId(), order.getTotal());
        }
        log.info("Order {} is now {}", orderId, next);
        return diningMapper.toResponse(order);
    }

    @Override
    public List<OrderResponse> getOpenOrders() {
        return orderRepository.findByStatusInOrderByPlacedAtAsc(List.of(OrderStatus.PLACED, OrderStatus.PREPARING))
                .stream().map(diningMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public TableReservationResponse bookTable(TableReservationRequest request) {
        LocalDateTime slot = request.reservedAt().withSecond(0).withNano(0);
        if (slot.getMinute() % 30 != 0) {
            throw new BusinessRuleException("Tables are booked on the hour or half hour");
        }
        long booked = tableRepository.coversAt(slot);
        if (booked + request.partySize() > coversPerSlot) {
            throw new BusinessRuleException("Only " + (coversPerSlot - booked) + " covers left at " + slot.toLocalTime());
        }
        TableReservation table = new TableReservation();
        table.setGuestName(request.guestName());
        table.setPartySize(request.partySize());
        table.setReservedAt(slot);
        table.setNotes(request.notes());
        TableReservation saved = tableRepository.save(table);
        log.info("Table for {} booked at {}", saved.getPartySize(), slot);
        return diningMapper.toResponse(saved);
    }

    @Override
    public List<TableReservationResponse> getTables(LocalDate date) {
        return tableRepository.findByReservedAtGreaterThanEqualAndReservedAtLessThanOrderByReservedAtAsc(
                        date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .stream().map(diningMapper::toResponse).toList();
    }

    @Override
    public List<InHouseGuestResponse> getInHouseGuests() {
        return reservationRepository.findByStatusOrderByRoomNumberAsc(ReservationStatus.CHECKED_IN).stream()
                .map(r -> new InHouseGuestResponse(r.getId(), r.getRoom().getNumber(),
                        r.getGuest().getFirstName() + " " + r.getGuest().getLastName()))
                .toList();
    }
}
