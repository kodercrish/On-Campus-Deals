package com.oncampusdeals.marketplace.media;

import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.common.MinioProperties;

import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;

/** The only class that uses the MinIO SDK. */
@Component
public class MinioMediaStorage implements MediaStorage {

    private static final Logger log = LoggerFactory.getLogger(MinioMediaStorage.class);
    private static final String REGION = "us-east-1";   // fixed, so signing needs no network call

    private final MinioClient client;   // talks to MinIO from inside the cluster
    private final MinioClient signer;   // only signs URLs, using the address browsers can reach
    private final String bucket;
    private volatile boolean bucketReady;

    public MinioMediaStorage(MinioProperties props) {
        this.client = MinioClient.builder()
                .endpoint(props.endpoint())
                .credentials(props.accessKey(), props.secretKey())
                .region(REGION)
                .build();
        this.signer = MinioClient.builder()
                .endpoint(props.publicEndpoint())
                .credentials(props.accessKey(), props.secretKey())
                .region(REGION)
                .build();
        this.bucket = props.bucket();
        try {
            ensureBucket();
        } catch (RuntimeException e) {
            log.warn("MinIO is not reachable yet; the bucket will be created on first use ({})", e.getMessage());
        }
    }

    @Override
    public String uploadUrl(String objectKey, Duration validFor) {
        ensureBucket();
        return presign(Method.PUT, objectKey, validFor);
    }

    @Override
    public String downloadUrl(String objectKey, Duration validFor) {
        return presign(Method.GET, objectKey, validFor);
    }

    @Override
    public Optional<StoredObject> stat(String objectKey) {
        try {
            StatObjectResponse stat = client.statObject(StatObjectArgs.builder().bucket(bucket).object(objectKey).build());
            return Optional.of(new StoredObject(stat.size(), stat.contentType()));
        } catch (ErrorResponseException e) {
            String code = e.errorResponse().code();
            if ("NoSuchKey".equals(code) || "NoSuchObject".equals(code)) {
                return Optional.empty();
            }
            throw unavailable(e);
        } catch (Exception e) {
            throw unavailable(e);
        }
    }

    @Override
    public void delete(String objectKey) {
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
        } catch (Exception e) {
            throw unavailable(e);
        }
    }

    private String presign(Method method, String objectKey, Duration validFor) {
        try {
            return signer.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(method)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry((int) validFor.toSeconds())
                    .build());
        } catch (Exception e) {
            throw unavailable(e);
        }
    }

    private void ensureBucket() {
        if (bucketReady) {
            return;
        }
        try {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            bucketReady = true;
        } catch (Exception e) {
            throw unavailable(e);
        }
    }

    private static ApiException unavailable(Exception cause) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
                "File storage is not available right now", cause);
    }
}
