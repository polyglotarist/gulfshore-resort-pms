package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Shift;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    @EntityGraph(attributePaths = "employee")
    List<Shift> findByShiftDateBetweenOrderByShiftDateAscStartTimeAsc(LocalDate from, LocalDate to);

    List<Shift> findByEmployeeIdAndShiftDateBetweenOrderByShiftDateAscStartTimeAsc(Long employeeId, LocalDate from, LocalDate to);

    @Query("""
        select case when count(s) > 0 then true else false end
        from Shift s
        where s.employee.id = :employeeId and s.shiftDate = :day
          and s.startTime < :endTime and s.endTime > :startTime
        """)
    boolean existsOverlapping(@Param("employeeId") Long employeeId, @Param("day") LocalDate day,
                              @Param("startTime") LocalTime startTime, @Param("endTime") LocalTime endTime);
}
