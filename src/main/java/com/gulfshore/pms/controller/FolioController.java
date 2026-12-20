package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.request.PostChargeRequest;
import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/folios")
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Guest folios, charges and payments")
public class FolioController {

    private final FolioService folioService;
    private final ReceiptDeliveryService receiptDeliveryService;

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
    @Operation(summary = "Get a folio with all charges, payments and the balance")
    public FolioResponse getById(@PathVariable Long id) {
        return folioService.getById(id);
    }

    @GetMapping("/by-reservation/{reservationId}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF','SPA_STAFF','CONCIERGE')")
    @Operation(summary = "Find the folio of a reservation")
    public FolioResponse getByReservation(@PathVariable Long reservationId) {
        return folioService.getByReservation(reservationId);
    }

    @PostMapping("/{id}/charges")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF','SPA_STAFF','CONCIERGE')")
    @Operation(summary = "Post a charge (tax is added automatically)")
    public FolioResponse postCharge(@PathVariable Long id, @Valid @RequestBody PostChargeRequest request) {
        return folioService.postCharge(id, request);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
    @Operation(summary = "Take a payment (card tokens: tok_visa approves, tok_decline declines)")
    @ApiResponse(responseCode = "402", description = "Card declined")
    public FolioResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
        return folioService.pay(id, request);
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST')")
    @Operation(summary = "Email or text the bill, to the guest's own address unless another is given")
    public ReceiptSentResponse send(@PathVariable Long id, @Valid @RequestBody SendReceiptRequest request) {
        return receiptDeliveryService.sendBill(id, request);
    }
}
