package com.enterprise.crm.opportunity.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
public class LineItemResponse {
    private UUID       id;
    private UUID       opportunityId;
    private String     productName;
    private String     description;
    private int        quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountPct;
    private BigDecimal totalPrice;
    private Instant    createdAt;
    private Instant    updatedAt;
}
