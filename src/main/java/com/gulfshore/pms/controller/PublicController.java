package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.response.RoomTypeResponse;
import com.gulfshore.pms.dto.response.StayOptionResponse;
import com.gulfshore.pms.service.PublicCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** The booking site's catalogue. No login: anyone can see room types, prices and how many are left. */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
@Tag(name = "Booking site", description = "Public room types and prices")
public class PublicController {

    private final PublicCatalogService catalogService;

    @GetMapping("/room-types")
    @Operation(summary = "Room types, cheapest first", security = {})
    public List<RoomTypeResponse> roomTypes() {
        return catalogService.roomTypes();
    }

    @GetMapping("/stays")
    @Operation(summary = "Room types that fit the party for these dates, with rooms left and a price on every rate plan", security = {})
    public List<StayOptionResponse> search(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
                                           @RequestParam(defaultValue = "2") int adults,
                                           @RequestParam(defaultValue = "0") int children) {
        return catalogService.search(checkIn, checkOut, adults, children);
    }
}
