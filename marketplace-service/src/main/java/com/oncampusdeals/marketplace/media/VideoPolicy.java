package com.oncampusdeals.marketplace.media;

import java.util.Set;

import org.springframework.stereotype.Component;

/** One video, 50 MB at most. */
@Component
public class VideoPolicy implements MediaPolicy {

    @Override
    public MediaType type() {
        return MediaType.VIDEO;
    }

    @Override
    public long maxSizeBytes() {
        return 50L * 1024 * 1024;
    }

    @Override
    public int maxPerListing() {
        return 1;
    }

    @Override
    public Set<String> allowedContentTypes() {
        return Set.of("video/mp4", "video/webm");
    }
}
