package com.oncampusdeals.marketplace.media;

import java.time.Duration;
import java.util.Optional;

/**
 * Where the files live. The rest of the service only knows this interface, so MinIO can be
 * replaced (S3, Azure Blob, ...) by writing one new class.
 */
public interface MediaStorage {

    /** A URL the browser can PUT the file to, valid for a limited time. */
    String uploadUrl(String objectKey, Duration validFor);

    /** A URL the browser can GET the file from, valid for a limited time. */
    String downloadUrl(String objectKey, Duration validFor);

    /** What is really stored under the key, or empty if nothing is. */
    Optional<StoredObject> stat(String objectKey);

    /** Deletes the file. Deleting something that is not there is not an error. */
    void delete(String objectKey);

    record StoredObject(long sizeBytes, String contentType) {
    }
}
