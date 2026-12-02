package com.oncampusdeals.marketplace.integration;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Looks up people's names, which belong to auth-service. */
public interface UserDirectory {

    /** Shown when a name cannot be found (or auth-service is down). */
    String UNKNOWN_NAME = "Campus user";

    /** Names for many users in one call. Ids that are not found are missing from the result. */
    Map<UUID, String> namesOf(Collection<UUID> userIds);
}
