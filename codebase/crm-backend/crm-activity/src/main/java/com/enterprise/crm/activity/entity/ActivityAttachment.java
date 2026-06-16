package com.enterprise.crm.activity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "activity_attachments")
public class ActivityAttachment extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "activity_id", nullable = false)
    private Activity activity;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false, length = 100)
    private String contentType;

    private long fileSizeBytes;

    /** S3 bucket where the file is stored. */
    @Column(nullable = false, length = 255)
    private String s3Bucket;

    /** S3 object key. */
    @Column(nullable = false, length = 1000)
    private String s3Key;

    /** ETag returned by S3 on upload — used for integrity checks. */
    @Column(length = 64)
    private String s3Etag;

    @Column(nullable = false)
    private boolean virusScanned = false;

    private boolean virusFree = false;
}
