package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.MenuCategory;

import java.math.BigDecimal;

public record MenuItemResponse(Long id, String name, MenuCategory category, BigDecimal price) {
}
