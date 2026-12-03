package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.dto.response.RoomResponse;
import com.gulfshore.pms.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations", description = "Availability, booking and cancellation")
public class ReservationController {

    private final ReservationService reservationService;

    @GetMapping("/availability")
    @Operation(summary = "Find rooms of a type that are free for the dates")
    public List<RoomResponse> availability(
            @RequestParam Long roomTypeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return reservationService.searchAvailability(roomTypeId, checkIn, checkOut);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
    @Operation(summary = "Book a room")
    @ApiResponse(responseCode = "201", description = "Reservation created")
    @ApiResponse(responseCode = "409", description = "No room available or invalid dates")
    public ResponseEntity<ReservationResponse> create(@Valid @RequestBody CreateReservationRequest request) {
        ReservationResponse created = reservationService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/reservations/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @PostAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','CONCIERGE') or returnObject.guestEmail() == authentication.name")
    @Operation(summary = "Get a reservation (guests can only see their own)")
    public ReservationResponse getById(@PathVariable Long id) {
        return reservationService.getById(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','CONCIERGE')")
    @Operation(summary = "A guest's stay history")
    public Page<ReservationResponse> getByGuest(@RequestParam Long guestId,
                                                @ParameterObject Pageable pageable) {
        return reservationService.getByGuest(guestId, pageable);
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
    @Operation(summary = "Cancel a reservation (late cancellation costs one night)")
    public ReservationResponse cancel(@PathVariable Long id) {
        return reservationService.cancel(id);
    }
}
