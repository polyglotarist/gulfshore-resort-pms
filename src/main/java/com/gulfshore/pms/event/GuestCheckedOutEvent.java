package com.gulfshore.pms.event;

public record GuestCheckedOutEvent(Long reservationId, Long roomId) {
}
