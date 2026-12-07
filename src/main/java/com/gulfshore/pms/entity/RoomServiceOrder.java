package com.gulfshore.pms.entity;

import com.gulfshore.pms.enums.OrderSettlement;
import com.gulfshore.pms.enums.OrderStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "room_service_order")
public class RoomServiceOrder extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    private String notes;

    @Column(nullable = false)
    private Instant placedAt;

    private Instant deliveredAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private OrderSettlement settlement;

    @Column(precision = 12, scale = 2)
    private BigDecimal tax;

    @Column(length = 64)
    private String paymentRef;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    public void addLine(OrderLine line) {
        line.setOrder(this);
        lines.add(line);
    }
}
