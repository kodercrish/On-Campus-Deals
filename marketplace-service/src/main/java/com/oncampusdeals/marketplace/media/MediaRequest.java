package com.oncampusdeals.marketplace.media;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** What the browser says it is about to upload. */
public record MediaRequest(@NotNull MediaType type, @NotBlank String contentType, @Positive long sizeBytes) {
}
