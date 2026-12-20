package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.DeliverRequest;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.request.TableReservationRequest;
import com.gulfshore.pms.dto.request.UpdateOrderStatusRequest;
import com.gulfshore.pms.dto.response.InHouseGuestResponse;
import com.gulfshore.pms.dto.response.MenuItemResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.dto.response.TableReservationResponse;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dining")
@RequiredArgsConstructor
@Tag(name = "Dining", description = "Menu, room service and restaurant tables")
public class DiningController {

    private final DiningService diningService;
    private final ReceiptDeliveryService receiptDeliveryService;

    @GetMapping("/menu")
    @Operation(summary = "Available menu items")
    public List<MenuItemResponse> menu() {
        return diningService.getMenu();
    }

    @GetMapping("/in-house")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF')")
    @Operation(summary = "Checked-in guests by room, for charging room service (no contact details)")
    public List<InHouseGuestResponse> inHouse() {
        return diningService.getInHouseGuests();
    }

    @PostMapping("/orders")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Place a room service order for a checked-in guest")
    public OrderResponse placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        return diningService.placeOrder(request);
    }

    @GetMapping("/orders/open")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','FNB_STAFF')")
    @Operation(summary = "Kitchen queue: placed and preparing orders, oldest first")
    public List<OrderResponse> openOrders() {
        return diningService.getOpenOrders();
    }

    @PatchMapping("/orders/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','FNB_STAFF')")
    @Operation(summary = "Move an order along; DELIVERED posts it to the guest's folio")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateOrderStatusRequest request) {
        return diningService.updateStatus(id, request.status());
    }

    @PostMapping("/orders/{id}/deliver")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','FNB_STAFF')")
    @Operation(summary = "Hand over an order: charge it to the room, or take card (tok_visa / tok_decline) or cash at the door")
    public OrderResponse deliver(@PathVariable Long id, @Valid @RequestBody DeliverRequest request) {
        return diningService.deliver(id, request);
    }

    @GetMapping("/orders/{id}/receipt")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF')")
    @Operation(summary = "Receipt of a delivered order")
    public ReceiptResponse receipt(@PathVariable Long id) {
        return diningService.receipt(id);
    }

    @PostMapping("/orders/{id}/receipt/send")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF')")
    @Operation(summary = "Email or text the receipt, to the guest's own address unless another is given")
    public ReceiptSentResponse sendReceipt(@PathVariable Long id, @Valid @RequestBody SendReceiptRequest request) {
        return receiptDeliveryService.send(id, request);
    }

    @PostMapping("/tables")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF','CONCIERGE')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a restaurant table (on the hour or half hour)")
    public TableReservationResponse bookTable(@Valid @RequestBody TableReservationRequest request) {
        return diningService.bookTable(request);
    }

    @GetMapping("/tables")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','FNB_STAFF','CONCIERGE')")
    @Operation(summary = "Table bookings for a day")
    public List<TableReservationResponse> tables(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return diningService.getTables(date);
    }
}
