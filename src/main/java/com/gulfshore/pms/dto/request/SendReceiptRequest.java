package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.ReceiptChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendReceiptRequest(
        @NotNull @Schema(example = "EMAIL") ReceiptChannel channel,
        @Size(max = 255) @Schema(example = "amelia.hart@example.com",
                description = "Email address or mobile number; leave out to use the one on the guest's profile") String to) {
}
