package com.gulfshore.pms.dto.response;

/** Just enough to charge room service to a stay: no contact details. */
public record InHouseGuestResponse(Long reservationId, String roomNumber, String guestName) {
}
