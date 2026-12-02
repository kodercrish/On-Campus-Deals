package com.oncampusdeals.marketplace.media;

import java.util.Set;

import org.springframework.stereotype.Component;

/** Up to 5 photos, 5 MB each. */
@Component
public class ImagePolicy implements MediaPolicy {

    @Override
    public MediaType type() {
        return MediaType.IMAGE;
    }

    @Override
    public long maxSizeBytes() {
        return 5L * 1024 * 1024;
    }

    @Override
    public int maxPerListing() {
        return 5;
    }

    @Override
    public Set<String> allowedContentTypes() {
        return Set.of("image/jpeg", "image/png", "image/webp");
    }
}
