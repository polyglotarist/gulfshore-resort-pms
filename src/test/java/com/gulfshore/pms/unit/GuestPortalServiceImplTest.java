package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.GuestBookingRequest;
import com.gulfshore.pms.dto.request.GuestOrderRequest;
import com.gulfshore.pms.dto.request.OrderLineRequest;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.enums.OrderStatus;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.integration.PaymentGateway;
import com.gulfshore.pms.integration.PaymentResult;
import com.gulfshore.pms.mapper.GuestMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.ReservationService;
import com.gulfshore.pms.service.impl.GuestPortalServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuestPortalServiceImplTest {

    private static final String EMAIL = "amelia.hart@example.com";
    private static final LocalDate IN = LocalDate.now().plusDays(10);

    @Mock GuestRepository guestRepository;
    @Mock GuestMapper guestMapper;
    @Mock ReservationService reservationService;
    @Mock PaymentGateway paymentGateway;
    @Mock DiningService diningService;
    @Mock com.gulfshore.pms.service.ReceiptDeliveryService receiptDeliveryService;
    @InjectMocks GuestPortalServiceImpl portal;

    @Test
    void book_verifiesTheCard_thenBooksForTheCallersOwnGuestRecord() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(paymentGateway.verify("tok_visa")).thenReturn(new PaymentResult(true, null, "Card verified"));
        when(reservationService.create(any())).thenReturn(reservation(30L, 7L));

        portal.book(EMAIL, booking("tok_visa", 3));

        verify(reservationService).create(argThat(r -> r.guestId().equals(7L) && r.roomTypeId().equals(1L) && r.checkIn().equals(IN)));
    }

    @Test
    void book_withADeclinedCard_booksNothing() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(paymentGateway.verify("tok_decline")).thenReturn(new PaymentResult(false, null, "Card declined by issuer"));

        assertThatThrownBy(() -> portal.book(EMAIL, booking("tok_decline", 3)))
                .isInstanceOf(PaymentDeclinedException.class).hasMessage("Card declined by issuer");
        verifyNoInteractions(reservationService);
    }

    @Test
    void book_longerThanThirtyNights_goesThroughTheFrontDesk() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));

        assertThatThrownBy(() -> portal.book(EMAIL, booking("tok_visa", 31))).isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(paymentGateway, reservationService);
    }

    @Test
    void cancel_someoneElsesBooking_looksLikeItDoesNotExist() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(reservationService.getById(30L)).thenReturn(reservation(30L, 99L));

        assertThatThrownBy(() -> portal.cancel(EMAIL, 30L)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Reservation 30 not found");
        verify(reservationService, never()).cancel(any());
    }

    @Test
    void cancel_ownBooking_usesTheUsualRules() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(reservationService.getById(30L)).thenReturn(reservation(30L, 7L));
        when(reservationService.cancel(30L)).thenReturn(reservation(30L, 7L));

        assertThat(portal.cancel(EMAIL, 30L).id()).isEqualTo(30L);
    }

    @Test
    void aLoginWithNoGuestRecord_orAnAnonymisedOne_hasNoProfile() {
        Guest anonymised = guest(7L);
        anonymised.setAnonymised(true);
        when(guestRepository.findByEmailIgnoreCase("guest@gulfshore.test")).thenReturn(Optional.empty());
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(anonymised));

        assertThatThrownBy(() -> portal.profile("guest@gulfshore.test")).hasMessage("No guest profile is linked to this login");
        assertThatThrownBy(() -> portal.myReservations(EMAIL)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void order_goesToTheRoomTheGuestIsCheckedInTo() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(reservationService.getByGuest(org.mockito.ArgumentMatchers.eq(7L), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(reservation(30L, 7L), inHouse(31L))));
        List<OrderLineRequest> lines = List.of(new OrderLineRequest(5L, 2));

        portal.order(EMAIL, new GuestOrderRequest(lines, "No onions"));

        verify(diningService).placeOrder(argThat(r -> r.reservationId().equals(31L) && r.lines().equals(lines) && r.notes().equals("No onions")));
    }

    @Test
    void order_withoutBeingCheckedIn_isRefused() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(reservationService.getByGuest(org.mockito.ArgumentMatchers.eq(7L), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(reservation(30L, 7L))));

        assertThatThrownBy(() -> portal.order(EMAIL, new GuestOrderRequest(List.of(new OrderLineRequest(5L, 1)), null)))
                .isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("not checked in");
        verifyNoInteractions(diningService);
    }

    @Test
    void receipt_ofSomeoneElsesOrder_looksLikeItDoesNotExist() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(diningService.ordersForGuest(7L)).thenReturn(List.of(order(40L)));

        assertThatThrownBy(() -> portal.receipt(EMAIL, 41L)).hasMessage("Order 41 not found");
        portal.receipt(EMAIL, 40L);
        verify(diningService).receipt(40L);
        verify(diningService, never()).receipt(41L);
    }

    @Test
    void sendReceipt_onlyForOnesOwnOrder() {
        when(guestRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(guest(7L)));
        when(diningService.ordersForGuest(7L)).thenReturn(List.of(order(40L)));
        var request = new com.gulfshore.pms.dto.request.SendReceiptRequest(com.gulfshore.pms.enums.ReceiptChannel.EMAIL, null);

        assertThatThrownBy(() -> portal.sendReceipt(EMAIL, 41L, request)).hasMessage("Order 41 not found");
        verifyNoInteractions(receiptDeliveryService);
        portal.sendReceipt(EMAIL, 40L, request);
        verify(receiptDeliveryService).send(40L, request);
    }

    private static OrderResponse order(Long id) {
        return new OrderResponse(id, 31L, "412", OrderStatus.DELIVERED, List.of(), java.math.BigDecimal.TEN, null, null, null, null, null, null);
    }

    private static ReservationResponse inHouse(Long id) {
        return new ReservationResponse(id, "GSIN", 7L, "Amelia Hart", EMAIL, 1L, "412", "GVK", LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(2), 2, 0, ReservationStatus.CHECKED_IN, RatePlan.BEST_AVAILABLE, null, null, null);
    }

    private static GuestBookingRequest booking(String card, int nights) {
        return new GuestBookingRequest(1L, IN, IN.plusDays(nights), 2, 0, RatePlan.BEST_AVAILABLE, card);
    }

    private static Guest guest(Long id) {
        Guest g = new Guest();
        g.setId(id);
        g.setEmail(EMAIL);
        return g;
    }

    private static ReservationResponse reservation(Long id, Long guestId) {
        return new ReservationResponse(id, "GSABC", guestId, "Amelia Hart", EMAIL, 1L, "101", "GVK", IN, IN.plusDays(3),
                2, 0, ReservationStatus.CONFIRMED, RatePlan.BEST_AVAILABLE, null, null, null);
    }
}
