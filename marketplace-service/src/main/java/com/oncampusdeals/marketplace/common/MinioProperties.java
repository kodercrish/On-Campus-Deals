package com.oncampusdeals.marketplace.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO settings (prefix "minio").
 *
 * @param endpoint       address of MinIO as seen from this service (inside the cluster)
 * @param publicEndpoint address of MinIO as seen from the browser; used in pre-signed URLs
 */
@ConfigurationProperties(prefix = "minio")
public record MinioProperties(String endpoint, String publicEndpoint, String accessKey, String secretKey,
        String bucket) {
}
