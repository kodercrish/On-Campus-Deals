package com.oncampusdeals.chat.integration;

import java.util.UUID;

import com.oncampusdeals.chat.chat.MessageView;

/**
 * "A message was saved." Every replica receives it and pushes it to the buyer's and the
 * seller's open sockets that it happens to hold.
 *
 * @param clientMessageId the id the sender's page gave the message (null if it came over REST)
 */
public record ChatEvent(UUID chatId, UUID buyerId, UUID sellerId, MessageView message, String clientMessageId) {
}
