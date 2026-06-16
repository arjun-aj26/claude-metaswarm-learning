package com.enterprise.crm.opportunity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "opportunities")
public class Opportunity extends BaseAuditEntity {

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pipeline_id", nullable = false)
    private Pipeline pipeline;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false)
    private PipelineStage stage;

    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    /** Computed: amount * stage.probability / 100 — managed by application layer. */
    @Column(name = "weighted_amount", precision = 18, scale = 2)
    private BigDecimal weightedAmount;

    @Column(length = 3)
    private String currencyCode;

    private LocalDate closeDate;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private ForecastCategory forecastCategory = ForecastCategory.PIPELINE;

    @Column(length = 2000)
    private String description;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "team_id")
    private UUID teamId;

    /** Lead this opportunity was converted from, if applicable. */
    @Column(name = "source_lead_id")
    private UUID sourceLeadId;

    @Column(name = "competitor_names")
    @Type(JsonBinaryType.class)
    private List<String> competitorNames;

    @Column(name = "custom_fields")
    @Type(JsonBinaryType.class)
    private Map<String, Object> customFields;

    @OneToMany(mappedBy = "opportunity", cascade = CascadeType.ALL, orphanRemoval = true,
               fetch = FetchType.LAZY)
    private List<LineItem> lineItems;

    public enum ForecastCategory {
        PIPELINE, BEST_CASE, COMMIT, CLOSED_WON, CLOSED_LOST, OMITTED
    }

    /** Recalculate weighted amount from stage probability. */
    public void recalculateWeightedAmount() {
        if (amount != null && stage != null) {
            weightedAmount = amount.multiply(
                    BigDecimal.valueOf(stage.getProbability())
                              .divide(BigDecimal.valueOf(100)));
        }
    }
}
