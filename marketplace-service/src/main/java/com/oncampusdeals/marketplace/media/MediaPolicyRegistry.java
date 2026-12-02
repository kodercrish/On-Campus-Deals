package com.oncampusdeals.marketplace.media;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/** Finds the policy for a media type, so no code needs "if image ... else if video". */
@Component
public class MediaPolicyRegistry {

    private final Map<MediaType, MediaPolicy> policies = new EnumMap<>(MediaType.class);

    public MediaPolicyRegistry(List<MediaPolicy> all) {
        all.forEach(policy -> policies.put(policy.type(), policy));
    }

    public MediaPolicy get(MediaType type) {
        MediaPolicy policy = policies.get(type);
        if (policy == null) {
            throw new IllegalStateException("No media policy for " + type);
        }
        return policy;
    }
}
