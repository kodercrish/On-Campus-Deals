package com.oncampusdeals.marketplace.media;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Storage that lives in a map, so tests need no MinIO. */
class FakeMediaStorage implements MediaStorage {

    private final Map<String, StoredObject> objects = new HashMap<>();

    /** Pretend the browser has uploaded a file. */
    void put(String objectKey, long sizeBytes, String contentType) {
        objects.put(objectKey, new StoredObject(sizeBytes, contentType));
    }

    boolean has(String objectKey) {
        return objects.containsKey(objectKey);
    }

    @Override
    public String uploadUrl(String objectKey, Duration validFor) {
        return "https://storage.test/upload/" + objectKey;
    }

    @Override
    public String downloadUrl(String objectKey, Duration validFor) {
        return "https://storage.test/view/" + objectKey;
    }

    @Override
    public Optional<StoredObject> stat(String objectKey) {
        return Optional.ofNullable(objects.get(objectKey));
    }

    @Override
    public void delete(String objectKey) {
        objects.remove(objectKey);
    }
}
