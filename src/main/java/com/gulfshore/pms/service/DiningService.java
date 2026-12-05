package com.gulfshore.pms.service;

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
    OrderResponse updateStatus(Long orderId, OrderStatus next);
    List<OrderResponse> getOpenOrders();
    TableReservationResponse bookTable(TableReservationRequest request);
    List<TableReservationResponse> getTables(LocalDate date);

    /** Checked-in guests that room service can charge, by room. */
    List<InHouseGuestResponse> getInHouseGuests();
}
