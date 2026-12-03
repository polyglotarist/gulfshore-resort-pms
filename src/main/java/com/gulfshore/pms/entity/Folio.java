package com.gulfshore.pms.entity;

import com.gulfshore.pms.enums.FolioStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "folio")
public class Folio extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FolioStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @OneToMany(mappedBy = "folio", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("postedAt")
    private List<Charge> charges = new ArrayList<>();

    @OneToMany(mappedBy = "folio", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("paidAt")
    private List<Payment> payments = new ArrayList<>();

    public void addCharge(Charge charge) {
        charge.setFolio(this);
        charges.add(charge);
    }

    public void addPayment(Payment payment) {
        payment.setFolio(this);
        payments.add(payment);
    }

    public BigDecimal totalCharges() {
        return charges.stream()
                .map(c -> c.getAmount().add(c.getTaxAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalPaid() {
        return payments.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal balance() {
        return totalCharges().subtract(totalPaid());
    }
}
