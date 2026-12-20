package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.GuestBookingRequest;
import com.gulfshore.pms.dto.request.GuestOrderRequest;
import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.service.GuestPortalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A signed-in guest's own stays. Everything here is scoped to the caller; staff use the other endpoints. */
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
@PreAuthorize("hasRole('GUEST')")
@Tag(name = "Guest portal", description = "A guest's own profile and bookings")
public class GuestPortalController {

    private final GuestPortalService portalService;

    @GetMapping("/profile")
    @Operation(summary = "My guest profile")
    public GuestResponse profile(Authentication authentication) {
        return portalService.profile(authentication.getName());
    }

    @GetMapping("/reservations")
    @Operation(summary = "My bookings, latest arrival first")
    public List<ReservationResponse> reservations(Authentication authentication) {
        return portalService.myReservations(authentication.getName());
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a stay for myself; the card (tok_visa / tok_decline) guarantees it and is charged at the resort")
    public ReservationResponse book(Authentication authentication, @Valid @RequestBody GuestBookingRequest request) {
        return portalService.book(authentication.getName(), request);
    }

    @GetMapping("/stay")
    @Operation(summary = "The stay I'm checked in to now (404 if none)")
    public ReservationResponse stay(Authentication authentication) {
        return portalService.currentStay(authentication.getName());
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Order room service to my room (menu: GET /api/v1/dining/menu)")
    public OrderResponse order(Authentication authentication, @Valid @RequestBody GuestOrderRequest request) {
        return portalService.order(authentication.getName(), request);
    }

    @GetMapping("/orders")
    @Operation(summary = "My room service orders, newest first, with their status")
    public List<OrderResponse> orders(Authentication authentication) {
        return portalService.myOrders(authentication.getName());
    }

    @GetMapping("/orders/{id}/receipt")
    @Operation(summary = "Receipt of one of my delivered orders")
    public ReceiptResponse receipt(Authentication authentication, @PathVariable Long id) {
        return portalService.receipt(authentication.getName(), id);
    }

    @PostMapping("/orders/{id}/receipt/send")
    @Operation(summary = "Email or text me the receipt of one of my delivered orders")
    public ReceiptSentResponse sendReceipt(Authentication authentication, @PathVariable Long id,
                                           @Valid @RequestBody SendReceiptRequest request) {
        return portalService.sendReceipt(authentication.getName(), id, request);
    }

    @PatchMapping("/reservations/{id}/cancel")
    @Operation(summary = "Cancel one of my bookings (same fee rules as the front desk)")
    public ReservationResponse cancel(Authentication authentication, @PathVariable Long id) {
        return portalService.cancel(authentication.getName(), id);
    }
}
