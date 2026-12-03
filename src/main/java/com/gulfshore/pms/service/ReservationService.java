package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.dto.response.RoomResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface ReservationService {
    List<RoomResponse> searchAvailability(Long roomTypeId, LocalDate checkIn, LocalDate checkOut);
    ReservationResponse create(CreateReservationRequest request);
    ReservationResponse getById(Long id);
    Page<ReservationResponse> getByGuest(Long guestId, Pageable pageable);
    ReservationResponse cancel(Long id);
}
