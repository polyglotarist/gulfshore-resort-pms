package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record GuestRequest(
    @NotBlank @Size(max = 100) @Schema(example = "Amelia") String firstName,
    @NotBlank @Size(max = 100) @Schema(example = "Hart") String lastName,
    @NotBlank @Email @Schema(example = "amelia.hart@example.com") String email,
    @Size(max = 30) @Schema(example = "+1 239 555 0142") String phone,
    @Size(min = 2, max = 2) @Schema(example = "US") String nationality,
    @Past @Schema(example = "1985-04-12") LocalDate dateOfBirth,
    boolean vip,
    @Size(max = 30) @Schema(example = "FEATHER") String preferredPillow,
    @Size(max = 255) @Schema(example = "Shellfish") String allergies,
    @Size(max = 1000) @Schema(example = "High floor, Gulf view") String specialRequests) {
}
