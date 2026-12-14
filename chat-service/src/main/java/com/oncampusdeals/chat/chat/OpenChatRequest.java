package com.oncampusdeals.chat.chat;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record OpenChatRequest(@NotNull UUID listingId) {
}
