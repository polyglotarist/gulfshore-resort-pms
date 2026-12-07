package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.response.RoomTypeResponse;
import com.gulfshore.pms.dto.response.StayOptionResponse;

import java.time.LocalDate;
import java.util.List;

/** What the public booking site may know: room types and prices, never who is staying. */
public interface PublicCatalogService {

    List<RoomTypeResponse> roomTypes();

    /** Room types that fit the party, cheapest first, with rooms left and a quote on every rate plan. */
    List<StayOptionResponse> search(LocalDate checkIn, LocalDate checkOut, int adults, int children);
}
