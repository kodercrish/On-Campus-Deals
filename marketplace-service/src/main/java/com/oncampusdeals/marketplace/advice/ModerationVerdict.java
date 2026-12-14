package com.oncampusdeals.marketplace.advice;

/** Whether the moderation model thinks a listing breaks the rules. */
public record ModerationVerdict(boolean flagged, double score, String modelVersion) {
}
