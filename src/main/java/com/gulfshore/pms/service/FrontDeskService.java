package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.response.CheckInResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;

public interface FrontDeskService {
    CheckInResponse checkIn(Long reservationId);
    ReservationResponse checkOut(Long reservationId);
    ReservationResponse changeRoom(Long reservationId, Long newRoomId);
}
