package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** A checked-in guest ordering for their own room: the stay is theirs, so it isn't sent. */
public record GuestOrderRequest(
        @NotEmpty List<@Valid OrderLineRequest> lines,
        @Size(max = 255) @Schema(example = "No onions, please") String notes) {
}
