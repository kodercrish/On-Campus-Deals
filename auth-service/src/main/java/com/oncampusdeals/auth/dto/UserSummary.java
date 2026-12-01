package com.oncampusdeals.auth.dto;

import java.util.UUID;

/** The little other services need to show a person: id and name (no email). */
public record UserSummary(UUID userId, String name) {
}
