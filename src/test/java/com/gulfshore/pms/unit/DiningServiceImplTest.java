package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.DeliverRequest;
import com.gulfshore.pms.dto.request.OrderLineRequest;
import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.response.ChargeResponse;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.dto.response.PaymentResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.enums.OrderSettlement;
import com.gulfshore.pms.enums.PaymentMethod;
import com.gulfshore.pms.exception.PaymentDeclinedException;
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
import static org.mockito.ArgumentMatchers.eq;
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

    /** What the folio answers when the order's 64.00 is posted: tax 11.5% = 7.36. */
    private void folioPostsTheCharge() {
        when(folioService.postCharge(5L, ChargeOutlet.ROOM_SERVICE, "Room service order #9", new BigDecimal("64.00")))
                .thenReturn(new ChargeResponse(1L, ChargeOutlet.ROOM_SERVICE, "Room service order #9",
                        new BigDecimal("64.00"), new BigDecimal("7.36"), Instant.now()));
    }

    @Test
    void delivered_postsChargeToFolio_asARoomCharge() {
        RoomServiceOrder order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        folioPostsTheCharge();

        service.updateStatus(9L, OrderStatus.DELIVERED);

        assertThat(order.getDeliveredAt()).isNotNull();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getSettlement()).isEqualTo(OrderSettlement.ROOM_CHARGE);
        assertThat(order.getTax()).isEqualByComparingTo("7.36");
        verify(folioService, never()).payForReservation(any(), any());
    }

    @Test
    void deliver_paidByCard_takesTheTotalWithTaxAndKeepsTheReference() {
        RoomServiceOrder order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        folioPostsTheCharge();
        when(folioService.payForReservation(5L, new PaymentRequest(PaymentMethod.CARD, new BigDecimal("71.36"), "tok_visa")))
                .thenReturn(new PaymentResponse(3L, PaymentMethod.CARD, new BigDecimal("71.36"), "MOCK-1234ABCD", Instant.now()));

        OrderResponse delivered = service.deliver(9L, new DeliverRequest(OrderSettlement.CARD, "tok_visa"));

        assertThat(delivered.settlement()).isEqualTo(OrderSettlement.CARD);
        assertThat(delivered.paymentRef()).isEqualTo("MOCK-1234ABCD");
        assertThat(delivered.status()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void deliver_paidInCash_isRecordedAsCash() {
        RoomServiceOrder order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        folioPostsTheCharge();
        when(folioService.payForReservation(eq(5L), any()))
                .thenReturn(new PaymentResponse(3L, PaymentMethod.CASH, new BigDecimal("71.36"), "CASH-1", Instant.now()));

        service.deliver(9L, new DeliverRequest(OrderSettlement.CASH, null));

        verify(folioService).payForReservation(5L, new PaymentRequest(PaymentMethod.CASH, new BigDecimal("71.36"), null));
        assertThat(order.getSettlement()).isEqualTo(OrderSettlement.CASH);
    }

    @Test
    void deliver_withADeclinedCard_leavesTheOrderPreparing() {
        RoomServiceOrder order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        folioPostsTheCharge();
        when(folioService.payForReservation(eq(5L), any())).thenThrow(new PaymentDeclinedException("Card declined by issuer"));

        assertThatThrownBy(() -> service.deliver(9L, new DeliverRequest(OrderSettlement.CARD, "tok_decline")))
                .isInstanceOf(PaymentDeclinedException.class);
        // in the app the transaction is rolled back too, charge included (see DiningIT)
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);
        assertThat(order.getSettlement()).isNull();
    }

    @Test
    void deliver_anOrderNotYetBeingPrepared_isRefused() {
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order(OrderStatus.PLACED)));

        assertThatThrownBy(() -> service.deliver(9L, new DeliverRequest(OrderSettlement.ROOM_CHARGE, null)))
                .isInstanceOf(BusinessRuleException.class);
        verify(folioService, never()).postCharge(any(), any(), any(), any());
    }

    @Test
    void receipt_ofADeliveredOrder_addsTheTax_andSaysHowItWasPaid() {
        Guest guest = new Guest();
        guest.setFirstName("Amelia");
        guest.setLastName("Hart");
        reservation.setGuest(guest);
        reservation.setConfirmationCode("GSABC12345");
        RoomServiceOrder order = order(OrderStatus.DELIVERED);
        order.setTax(new BigDecimal("7.36"));
        order.setSettlement(OrderSettlement.CARD);
        order.setPaymentRef("MOCK-1234ABCD");
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        when(folioService.getByReservation(5L)).thenReturn(new FolioResponse(1L, 5L, "GSABC12345", null, "USD",
                List.of(), List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));

        ReceiptResponse receipt = service.receipt(9L);

        assertThat(receipt.receiptNumber()).isEqualTo("RS-000009");
        assertThat(receipt.guestName()).isEqualTo("Amelia Hart");
        assertThat(receipt.roomNumber()).isEqualTo("412");
        assertThat(receipt.subtotal()).isEqualByComparingTo("64.00");
        assertThat(receipt.total()).isEqualByComparingTo("71.36");
        assertThat(receipt.settlement()).isEqualTo(OrderSettlement.CARD);
        assertThat(receipt.paymentRef()).isEqualTo("MOCK-1234ABCD");
    }

    @Test
    void receipt_beforeDelivery_isRefused() {
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order(OrderStatus.PREPARING)));

        assertThatThrownBy(() -> service.receipt(9L)).hasMessageContaining("once the order is delivered");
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
