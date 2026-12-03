package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        Long reservationId,
        String roomNumber,
        OrderStatus status,
        List<OrderLineResponse> lines,
        BigDecimal total,
        String notes,
        Instant placedAt,
        Instant deliveredAt) {
}
