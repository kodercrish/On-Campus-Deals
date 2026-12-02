package com.oncampusdeals.marketplace.media;

import java.util.Set;

import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;

/** The rules for one kind of media. A new kind of media is one new implementation. */
public interface MediaPolicy {

    MediaType type();

    long maxSizeBytes();

    int maxPerListing();

    Set<String> allowedContentTypes();

    default void validate(String contentType, long sizeBytes) {
        if (!allowedContentTypes().contains(contentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEDIA",
                    "Allowed file types: " + String.join(", ", allowedContentTypes()));
        }
        if (sizeBytes <= 0 || sizeBytes > maxSizeBytes()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEDIA",
                    "The file must be at most " + maxSizeBytes() / (1024 * 1024) + " MB");
        }
    }
}
