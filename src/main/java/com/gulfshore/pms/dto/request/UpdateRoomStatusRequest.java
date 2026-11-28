package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.RoomStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateRoomStatusRequest(@NotNull @Schema(example = "OUT_OF_ORDER") RoomStatus status) {
}
