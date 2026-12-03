package com.gulfshore.pms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shift")
public class Shift extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(nullable = false)
    private LocalDate shiftDate;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    private String notes;

    /** An end time at or before the start time means the shift ends the next morning (e.g. 23:00-07:00). */
    public boolean endsNextDay() {
        return !endTime.isAfter(startTime);
    }

    public LocalDateTime startsAt() {
        return shiftDate.atTime(startTime);
    }

    public LocalDateTime endsAt() {
        return (endsNextDay() ? shiftDate.plusDays(1) : shiftDate).atTime(endTime);
    }

    public boolean overlaps(Shift other) {
        return startsAt().isBefore(other.endsAt()) && endsAt().isAfter(other.startsAt());
    }
}
