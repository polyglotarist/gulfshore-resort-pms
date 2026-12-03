package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.Department;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmployeeRequest(
        @NotBlank @Size(max = 100) @Schema(example = "Marisol") String firstName,
        @NotBlank @Size(max = 100) @Schema(example = "Reyes") String lastName,
        @NotNull @Schema(example = "HOUSEKEEPING") Department department,
        @NotBlank @Size(max = 100) @Schema(example = "Room Attendant") String position,
        @Schema(example = "4") Long appUserId) {
}
