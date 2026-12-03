package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Shift;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    @EntityGraph(attributePaths = "employee")
    List<Shift> findByShiftDateBetweenOrderByShiftDateAscStartTimeAsc(LocalDate from, LocalDate to);

    List<Shift> findByEmployeeIdAndShiftDateBetweenOrderByShiftDateAscStartTimeAsc(Long employeeId, LocalDate from, LocalDate to);

}
