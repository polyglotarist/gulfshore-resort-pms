package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.EmployeeResponse;
import com.gulfshore.pms.dto.response.ShiftResponse;
import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.entity.Shift;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface StaffMapper {

    @Mapping(target = "email", source = "appUser.email")
    EmployeeResponse toResponse(Employee employee);

    @Mapping(target = "employeeId", source = "employee.id")
    @Mapping(target = "date", source = "shiftDate")
    @Mapping(target = "endsNextDay", expression = "java(s.endsNextDay())")
    @Mapping(target = "employeeName", expression = "java(s.getEmployee().getFirstName() + \" \" + s.getEmployee().getLastName())")
    ShiftResponse toResponse(Shift s);
}
