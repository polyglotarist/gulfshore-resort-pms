package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.GuestBookingRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;

import java.util.List;

/** A signed-in guest's own profile and bookings. Their guest record is the one with their login's email. */
public interface GuestPortalService {

    GuestResponse profile(String email);

    List<ReservationResponse> myReservations(String email);

    ReservationResponse book(String email, GuestBookingRequest request);

    ReservationResponse cancel(String email, Long reservationId);
}
