package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.Department;

public record EmployeeResponse(Long id, String firstName, String lastName, Department department,
                               String position, String email, boolean active) {
}
