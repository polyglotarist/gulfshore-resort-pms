package com.gulfshore.pms.entity;

import com.gulfshore.pms.enums.ChargeOutlet;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "charge")
public class Charge extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "folio_id")
    private Folio folio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChargeOutlet outlet;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount;

    @Column(nullable = false)
    private Instant postedAt;
}
