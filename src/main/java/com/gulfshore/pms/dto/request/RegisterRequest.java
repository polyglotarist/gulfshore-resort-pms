package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A guest creating their own account on the booking site. */
public record RegisterRequest(
        @NotBlank @Size(max = 100) @Schema(example = "Amelia") String firstName,
        @NotBlank @Size(max = 100) @Schema(example = "Hart") String lastName,
        @NotBlank @Email @Size(max = 255) @Schema(example = "amelia.hart@example.com") String email,
        @NotBlank @Size(min = 8, max = 72) @Schema(example = "Sunset2026!") String password,
        @Size(max = 30) @Schema(example = "+1 239 555 0142") String phone) {
}
