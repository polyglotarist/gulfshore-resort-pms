package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.GuestBookingRequest;
import com.gulfshore.pms.dto.request.GuestOrderRequest;
import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;

import java.util.List;

/** A signed-in guest's own profile and bookings. Their guest record is the one with their login's email. */
public interface GuestPortalService {

    GuestResponse profile(String email);

    List<ReservationResponse> myReservations(String email);

    ReservationResponse book(String email, GuestBookingRequest request);

    ReservationResponse cancel(String email, Long reservationId);

    /** The stay the guest is checked in to now; 404 if none. */
    ReservationResponse currentStay(String email);

    /** Room service to the room they're checked in to. */
    OrderResponse order(String email, GuestOrderRequest request);

    List<OrderResponse> myOrders(String email);

    /** The receipt of one of their own delivered orders. */
    ReceiptResponse receipt(String email, Long orderId);

    /** Emails or texts the receipt of one of their own delivered orders. */
    ReceiptSentResponse sendReceipt(String email, Long orderId, SendReceiptRequest request);
}
