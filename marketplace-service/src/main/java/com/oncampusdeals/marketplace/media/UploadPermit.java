package com.oncampusdeals.marketplace.media;

import java.util.UUID;

/** Permission to PUT one file straight to storage. Valid until it expires. */
public record UploadPermit(UUID mediaId, String uploadUrl, String method, int expiresInSeconds) {
}
