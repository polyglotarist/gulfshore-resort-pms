package com.gulfshore.pms.dto.response;

import java.math.BigDecimal;

public record OrderLineResponse(String menuItemName, Integer quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
}
