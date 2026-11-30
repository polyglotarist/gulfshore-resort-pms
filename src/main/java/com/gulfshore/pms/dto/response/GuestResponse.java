package com.gulfshore.pms.dto.response;

import java.time.LocalDate;

public record GuestResponse(
    Long id,
    String firstName,
    String lastName,
    String email,
    String phone,
    String nationality,
    LocalDate dateOfBirth,
    boolean vip,
    String preferredPillow,
    String allergies,
    String specialRequests,
    boolean anonymised) {
}
