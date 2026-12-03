package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.ChangeRoomRequest;
import com.gulfshore.pms.dto.response.CheckInResponse;
import com.gulfshore.pms.dto.response.FrontDeskBoardResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.service.FrontDeskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/front-desk")
@RequiredArgsConstructor
@Tag(name = "Front desk", description = "Check-in, check-out and room moves")
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
public class FrontDeskController {

    private final FrontDeskService frontDeskService;

    @PostMapping("/check-in/{reservationId}")
    @Operation(summary = "Check a guest in: room must be VACANT_CLEAN; posts the stay to the folio and issues a key")
    public CheckInResponse checkIn(@PathVariable Long reservationId) {
        return frontDeskService.checkIn(reservationId);
    }

    @PostMapping("/check-out/{reservationId}")
    @Operation(summary = "Check a guest out: folio must be fully paid")
    public ReservationResponse checkOut(@PathVariable Long reservationId) {
        return frontDeskService.checkOut(reservationId);
    }

    @GetMapping("/board")
    @Operation(summary = "The day's arrivals, departures and in-house guests (default: today)")
    public FrontDeskBoardResponse board(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return frontDeskService.board(date);
    }

    @PatchMapping("/reservations/{reservationId}/room")
    @Operation(summary = "Move a reservation to another room (upgrade or room change)")
    public ReservationResponse changeRoom(@PathVariable Long reservationId,
                                          @Valid @RequestBody ChangeRoomRequest request) {
        return frontDeskService.changeRoom(reservationId, request.roomId());
    }
}
