package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.OrderLineRequest;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.TableReservationRequest;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.entity.MenuItem;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomServiceOrder;
import com.gulfshore.pms.entity.TableReservation;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.OrderStatus;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.mapper.DiningMapper;
import com.gulfshore.pms.repository.MenuItemRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import com.gulfshore.pms.repository.RoomServiceOrderRepository;
import com.gulfshore.pms.repository.TableReservationRepository;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.impl.DiningServiceImpl;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.dto.response.InHouseGuestResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DiningServiceImplTest {

    @Mock MenuItemRepository menuItemRepository;
    @Mock RoomServiceOrderRepository orderRepository;
    @Mock TableReservationRepository tableRepository;
    @Mock ReservationRepository reservationRepository;
    @Mock FolioService folioService;
    DiningServiceImpl service;
    Reservation reservation;
    MenuItem grouper;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-01T19:00:00Z"), ZoneOffset.UTC);
        service = new DiningServiceImpl(menuItemRepository, orderRepository, tableRepository, reservationRepository,
                folioService, Mappers.getMapper(DiningMapper.class), clock, 40);
        Room room = new Room();
        room.setNumber("412");
        reservation = new Reservation();
        reservation.setId(5L);
        reservation.setRoom(room);
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        grouper = new MenuItem();
        grouper.setId(5L);
        grouper.setName("Blackened Grouper Sandwich");
        grouper.setPrice(new BigDecimal("32.00"));
    }

    private RoomServiceOrder order(OrderStatus status) {
        RoomServiceOrder order = new RoomServiceOrder();
        order.setId(9L);
        order.setReservation(reservation);
        order.setStatus(status);
        order.setTotal(new BigDecimal("64.00"));
        return order;
    }

    @Test
    void placeOrder_calculatesTotalFromMenuPrices() {
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(reservation));
        when(menuItemRepository.findById(5L)).thenReturn(Optional.of(grouper));
        when(orderRepository.save(any(RoomServiceOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.placeOrder(
                new PlaceOrderRequest(5L, List.of(new OrderLineRequest(5L, 2)), null));

        assertThat(response.total()).isEqualByComparingTo("64.00");
        assertThat(response.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(response.roomNumber()).isEqualTo("412");
        assertThat(response.lines().getFirst().menuItemName()).isEqualTo("Blackened Grouper Sandwich");
    }

    @Test
    void placeOrder_forGuestNotCheckedIn_isRejected() {
        reservation.setStatus(ReservationStatus.CONFIRMED);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(reservation));

        assertThatThrownBy(() -> service.placeOrder(
                new PlaceOrderRequest(5L, List.of(new OrderLineRequest(5L, 1)), null)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void placeOrder_withUnavailableItem_isRejected() {
        grouper.setAvailable(false);
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(reservation));
        when(menuItemRepository.findById(5L)).thenReturn(Optional.of(grouper));

        assertThatThrownBy(() -> service.placeOrder(
                new PlaceOrderRequest(5L, List.of(new OrderLineRequest(5L, 1)), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void delivered_postsChargeToFolio() {
        RoomServiceOrder order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));

        service.updateStatus(9L, OrderStatus.DELIVERED);

        verify(folioService).postCharge(5L, ChargeOutlet.ROOM_SERVICE, "Room service order #9", new BigDecimal("64.00"));
        assertThat(order.getDeliveredAt()).isNotNull();
    }

    @Test
    void cancelled_neverReachesTheBill() {
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order(OrderStatus.PLACED)));

        service.updateStatus(9L, OrderStatus.CANCELLED);

        verify(folioService, never()).postCharge(any(), any(), any(), any());
    }

    @Test
    void delivered_cannotGoBack() {
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order(OrderStatus.DELIVERED)));

        assertThatThrownBy(() -> service.updateStatus(9L, OrderStatus.PREPARING))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void bookTable_overCapacity_isRejected() {
        when(tableRepository.coversAt(any())).thenReturn(38L);

        assertThatThrownBy(() -> service.bookTable(new TableReservationRequest("Hart", 4,
                LocalDateTime.of(2026, 12, 20, 20, 0), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only 2 covers left");
    }

    @Test
    void bookTable_offSlot_isRejected() {
        assertThatThrownBy(() -> service.bookTable(new TableReservationRequest("Hart", 2,
                LocalDateTime.of(2026, 12, 20, 20, 15), null)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void bookTable_exactlyFillingTheSlot_isAllowed() {
        when(tableRepository.coversAt(any())).thenReturn(36L);
        when(tableRepository.save(any(TableReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.bookTable(new TableReservationRequest("Hart", 4,
                LocalDateTime.of(2026, 12, 20, 19, 30, 42), null)).reservedAt())
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 19, 30));
    }

    @Test
    void getInHouseGuests_listsCheckedInStaysByRoomWithoutContactDetails() {
        Guest hart = new Guest();
        hart.setFirstName("Amelia");
        hart.setLastName("Hart");
        hart.setEmail("amelia.hart@example.com");
        reservation.setGuest(hart);
        when(reservationRepository.findByStatusOrderByRoomNumberAsc(ReservationStatus.CHECKED_IN)).thenReturn(List.of(reservation));

        assertThat(service.getInHouseGuests())
                .containsExactly(new InHouseGuestResponse(5L, "412", "Amelia Hart"));
    }
}
