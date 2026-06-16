package com.enterprise.crm.activity.service;

import com.enterprise.crm.common.exception.CrmBusinessException;
import com.enterprise.crm.common.exception.ErrorCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3AttachmentService {

    private static final long   MAX_FILE_SIZE_BYTES = 25 * 1024 * 1024L; // 25 MB
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf", "image/jpeg", "image/png", "image/gif",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/plain", "text/csv", "application/zip");

    private final S3Client    s3Client;
    private final S3Presigner s3Presigner;

    @Value("${crm.storage.s3.bucket}")
    private String bucket;

    @Value("${crm.storage.s3.key-prefix:attachments}")
    private String keyPrefix;

    public record UploadResult(String bucket, String key, String etag, long sizeBytes) {}

    public UploadResult upload(MultipartFile file, UUID activityId, UUID tenantId) {
        validateFile(file);

        String key = "%s/%s/%s/%s".formatted(keyPrefix, tenantId, activityId, UUID.randomUUID());

        try {
            var putReq = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType(file.getContentType())
                    .contentLength(file.getSize())
                    .build();

            var response = s3Client.putObject(putReq, RequestBody.fromBytes(file.getBytes()));
            log.info("Uploaded attachment to s3://{}/{} etag={}", bucket, key, response.eTag());
            return new UploadResult(bucket, key, response.eTag(), file.getSize());

        } catch (IOException e) {
            throw new CrmBusinessException(ErrorCodes.ACT_ATTACHMENT_NOT_FOUND, "Failed to read upload stream");
        }
    }

    public String generatePresignedUrl(String key) {
        var presignReq = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(15))
                .getObjectRequest(GetObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .build())
                .build();
        return s3Presigner.presignGetObject(presignReq).url().toString();
    }

    public void delete(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        log.info("Deleted attachment s3://{}/{}", bucket, key);
    }

    private void validateFile(MultipartFile file) {
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new CrmBusinessException(ErrorCodes.ACT_ATTACHMENT_TOO_LARGE,
                    "File size exceeds 25 MB limit");
        }
        if (!ALLOWED_TYPES.contains(file.getContentType())) {
            throw new CrmBusinessException(ErrorCodes.ACT_ATTACHMENT_TYPE_NOT_ALLOWED,
                    "File type not allowed: " + file.getContentType());
        }
    }
}
