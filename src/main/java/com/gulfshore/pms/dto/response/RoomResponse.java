package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.RoomStatus;

public record RoomResponse(
        Long id,
        String number,
        Integer floor,
        String viewType,
        RoomStatus status,
        String roomTypeCode,
        String roomTypeName) {
}