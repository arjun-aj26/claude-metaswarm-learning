package com.enterprise.crm.opportunity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@Setter
@Entity
@Table(name = "line_items")
public class LineItem extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private Opportunity opportunity;

    @Column(nullable = false, length = 255)
    private String productName;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private int quantity = 1;

    @Column(name = "unit_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal unitPrice;

    /** Discount percentage 0-100. */
    @Column(precision = 5, scale = 2)
    private BigDecimal discountPct = BigDecimal.ZERO;

    /** Computed: quantity * unitPrice * (1 - discountPct / 100). */
    @Column(name = "total_price", precision = 18, scale = 2)
    private BigDecimal totalPrice;

    @PostLoad
    @PrePersist
    @PreUpdate
    public void computeTotalPrice() {
        if (unitPrice != null) {
            BigDecimal discount = discountPct != null ? discountPct : BigDecimal.ZERO;
            totalPrice = unitPrice
                    .multiply(BigDecimal.valueOf(quantity))
                    .multiply(BigDecimal.ONE.subtract(
                            discount.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP)))
                    .setScale(2, RoundingMode.HALF_UP);
        }
    }
}
