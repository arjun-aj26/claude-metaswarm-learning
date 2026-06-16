package com.enterprise.crm.opportunity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "pipeline_stages")
public class PipelineStage extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pipeline_id", nullable = false)
    private Pipeline pipeline;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private int displayOrder;

    /** Win probability percentage 0-100. */
    @Column(nullable = false)
    private int probability;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private StageType stageType = StageType.OPEN;

    public enum StageType {
        OPEN, WON, LOST
    }
}
