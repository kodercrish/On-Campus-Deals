import type { InfiniteData } from '@tanstack/react-query';
import type { ChatMessage } from '../../shared/types';

/**
 * How a chat's messages are kept in the query cache: pages of messages, newest first
 * (the same order the server sends them). These functions change that data without touching
 * the original, so they are easy to test and safe to use inside setQueryData.
 */
export type MessageCache = InfiniteData<ChatMessage[], string | undefined>;

export const messagesKey = (chatId: string) => ['chat', chatId, 'messages'] as const;

function mapMessages(cache: MessageCache, change: (message: ChatMessage) => ChatMessage | null): MessageCache {
  return {
    ...cache,
    pages: cache.pages.map((page) => page.flatMap((message) => change(message) ?? [])),
  };
}

function prepend(cache: MessageCache, message: ChatMessage): MessageCache {
  if (cache.pages.length === 0) {
    return { ...cache, pages: [[message]], pageParams: [undefined] };
  }
  const [first, ...rest] = cache.pages;
  return { ...cache, pages: [[message, ...first], ...rest] };
}

/** A message the user has just written. It shows at once, as "sending". */
export function addPending(cache: MessageCache, pending: ChatMessage): MessageCache {
  return prepend(cache, pending);
}

/**
 * A message that arrived from the server. If we already have it (the same id) nothing changes.
 * If it is the answer to a message we are sending, it takes that message's place.
 */
export function addMessage(cache: MessageCache, message: ChatMessage, clientMessageId: string | null): MessageCache {
  const all = cache.pages.flat();
  if (all.some((existing) => existing.id === message.id)) {
    return cache;
  }
  if (clientMessageId && all.some((existing) => existing.clientMessageId === clientMessageId)) {
    return mapMessages(cache, (existing) => (existing.clientMessageId === clientMessageId ? message : existing));
  }
  return prepend(cache, message);
}

/** The server refused a message (or it could not be sent): keep it on screen, marked as failed. */
export function markFailed(cache: MessageCache, clientMessageId: string, errorCode?: string): MessageCache {
  return mapMessages(cache, (message) =>
    message.clientMessageId === clientMessageId && message.state === 'sending'
      ? { ...message, state: 'failed', errorCode }
      : message,
  );
}

export function removeByClientId(cache: MessageCache, clientMessageId: string): MessageCache {
  return mapMessages(cache, (message) => (message.clientMessageId === clientMessageId ? null : message));
}

/** Oldest first, the order a chat window shows them in. */
export function inReadingOrder(cache: MessageCache | undefined): ChatMessage[] {
  return cache ? cache.pages.flat().reverse() : [];
}
