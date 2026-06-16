package com.enterprise.crm.activity.dto;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class AttachmentResponse {
    private UUID    id;
    private UUID    activityId;
    private String  fileName;
    private String  contentType;
    private long    fileSizeBytes;
    private String  downloadUrl; // pre-signed S3 URL — set at response time
    private boolean virusScanned;
    private boolean virusFree;
    private Instant createdAt;
}
