package com.enterprise.crm.opportunity.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class LineItemRequest {

    @NotBlank
    @Size(max = 255)
    private String productName;

    @Size(max = 1000)
    private String description;

    @Min(1)
    private int quantity = 1;

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal unitPrice;

    @DecimalMin("0.00") @DecimalMax("100.00")
    private BigDecimal discountPct;
}
