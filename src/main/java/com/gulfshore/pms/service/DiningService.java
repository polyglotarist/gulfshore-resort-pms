package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.DeliverRequest;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.TableReservationRequest;
import com.gulfshore.pms.dto.response.InHouseGuestResponse;
import com.gulfshore.pms.dto.response.MenuItemResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.TableReservationResponse;
import com.gulfshore.pms.enums.OrderStatus;

import java.time.LocalDate;
import java.util.List;

public interface DiningService {
    List<MenuItemResponse> getMenu();
    OrderResponse placeOrder(PlaceOrderRequest request);
    /** PLACED -> PREPARING -> DELIVERED, or CANCELLED. Delivering this way charges the order to the room. */
    OrderResponse updateStatus(Long orderId, OrderStatus next);

    /**
     * Hands over a PREPARING order. It is always posted to the folio with tax; paid by CARD or CASH, the payment
     * is taken there and then. A declined card leaves the order PREPARING with nothing charged.
     */
    OrderResponse deliver(Long orderId, DeliverRequest request);

    /** The receipt of a delivered order. */
    ReceiptResponse receipt(Long orderId);

    /** Every order a guest has placed, newest first. */
    List<OrderResponse> ordersForGuest(Long guestId);
    List<OrderResponse> getOpenOrders();
    TableReservationResponse bookTable(TableReservationRequest request);
    List<TableReservationResponse> getTables(LocalDate date);

    /** Checked-in guests that room service can charge, by room. */
    List<InHouseGuestResponse> getInHouseGuests();
}
