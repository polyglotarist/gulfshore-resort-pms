package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.request.GuestBookingRequest;
import com.gulfshore.pms.dto.request.GuestOrderRequest;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.integration.PaymentGateway;
import com.gulfshore.pms.integration.PaymentResult;
import com.gulfshore.pms.mapper.GuestMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.GuestPortalService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import com.gulfshore.pms.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuestPortalServiceImpl implements GuestPortalService {

    private final GuestRepository guestRepository;
    private final GuestMapper guestMapper;
    private final ReservationService reservationService;
    private final PaymentGateway paymentGateway;
    private final DiningService diningService;
    private final ReceiptDeliveryService receiptDeliveryService;

    @Override
    public GuestResponse profile(String email) {
        return guestMapper.toResponse(guestFor(email));
    }

    @Override
    public List<ReservationResponse> myReservations(String email) {
        return reservationService.getByGuest(guestFor(email).getId(),
                PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "checkIn"))).getContent();
    }

    @Override
    @Transactional
    public ReservationResponse book(String email, GuestBookingRequest request) {
        Guest guest = guestFor(email);
        if (ChronoUnit.DAYS.between(request.checkIn(), request.checkOut()) > PublicCatalogServiceImpl.MAX_NIGHTS) {
            throw new BusinessRuleException("Stays of more than " + PublicCatalogServiceImpl.MAX_NIGHTS
                    + " nights are booked through the front desk");
        }
        // The card guarantees the booking; nothing is charged until the stay
        PaymentResult card = paymentGateway.verify(request.cardToken());
        if (!card.approved()) {
            throw new PaymentDeclinedException(card.message());
        }
        ReservationResponse booked = reservationService.create(new CreateReservationRequest(guest.getId(),
                request.roomTypeId(), request.checkIn(), request.checkOut(), request.adults(), request.children(),
                request.ratePlan()));
        log.info("Guest {} booked {} online", guest.getId(), booked.confirmationCode());
        return booked;
    }

    @Override
    @Transactional
    public ReservationResponse cancel(String email, Long reservationId) {
        Guest guest = guestFor(email);
        ReservationResponse reservation = reservationService.getById(reservationId);
        if (!reservation.guestId().equals(guest.getId())) {
            // Someone else's booking looks the same as one that doesn't exist
            throw new ResourceNotFoundException("Reservation", reservationId);
        }
        return reservationService.cancel(reservationId);
    }

    @Override
    public ReservationResponse currentStay(String email) {
        return myReservations(email).stream()
                .filter(r -> r.status() == ReservationStatus.CHECKED_IN)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("You're not checked in, so room service isn't open to you yet"));
    }

    @Override
    @Transactional
    public OrderResponse order(String email, GuestOrderRequest request) {
        ReservationResponse stay = currentStay(email);
        return diningService.placeOrder(new PlaceOrderRequest(stay.id(), request.lines(), request.notes()));
    }

    @Override
    public List<OrderResponse> myOrders(String email) {
        return diningService.ordersForGuest(guestFor(email).getId());
    }

    @Override
    public ReceiptResponse receipt(String email, Long orderId) {
        requireOwnOrder(email, orderId);
        return diningService.receipt(orderId);
    }

    @Override
    public ReceiptSentResponse sendReceipt(String email, Long orderId, SendReceiptRequest request) {
        requireOwnOrder(email, orderId);
        return receiptDeliveryService.send(orderId, request);
    }

    private void requireOwnOrder(String email, Long orderId) {
        if (myOrders(email).stream().noneMatch(o -> o.id().equals(orderId))) {
            throw new ResourceNotFoundException("Order", orderId);
        }
    }

    private Guest guestFor(String email) {
        return guestRepository.findByEmailIgnoreCase(email)
                .filter(g -> !g.isAnonymised())
                .orElseThrow(() -> new ResourceNotFoundException("No guest profile is linked to this login"));
    }
}
