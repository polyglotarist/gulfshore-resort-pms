package com.gulfshore.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "guest")
public class Guest extends BaseEntity {

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(length = 2)
    private String nationality;

    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private boolean vip;

    @Column(length = 30)
    private String preferredPillow;

    private String allergies;

    @Column(length = 1000)
    private String specialRequests;

    @Column(nullable = false)
    private boolean anonymised;
}
