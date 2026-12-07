package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.OrderSettlement;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** A delivered room service order as a receipt: what, how much, tax, and how it was paid. */
public record ReceiptResponse(
        String receiptNumber,
        Long orderId,
        String guestName,
        String roomNumber,
        String confirmationCode,
        Instant placedAt,
        Instant deliveredAt,
        List<OrderLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal total,
        String currency,
        OrderSettlement settlement,
        String paymentRef) {
}
