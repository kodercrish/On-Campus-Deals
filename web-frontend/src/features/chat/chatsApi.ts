import { http } from '../../lib/httpClient';
import type { ChatView, MessageView, Page } from '../../shared/types';

/** Starts a chat on a listing, or returns the one that already exists. */
export function openChat(listingId: string): Promise<ChatView> {
  return http.post<ChatView>('/api/chats', { listingId });
}

export function fetchChats(page: number): Promise<Page<ChatView>> {
  return http.get<Page<ChatView>>(`/api/chats?page=${page}`);
}

export function fetchChat(chatId: string): Promise<ChatView> {
  return http.get<ChatView>(`/api/chats/${chatId}`);
}

/** Newest first. "before" is the time of the oldest message already loaded. */
export function fetchMessages(chatId: string, before: string | undefined, limit: number): Promise<MessageView[]> {
  const params = new URLSearchParams({ limit: String(limit) });
  if (before) params.set('before', before);
  return http.get<MessageView[]>(`/api/chats/${chatId}/messages?${params}`);
}

/** Everything in the chat counts as read (it is open on screen). */
export function markChatRead(chatId: string): Promise<void> {
  return http.post<void>(`/api/chats/${chatId}/read`);
}

/** Unread messages across all chats, for the badge in the header. */
export async function fetchUnreadCount(): Promise<number> {
  return (await http.get<{ count: number }>('/api/chats/unread')).count;
}

/** Sending without the socket: used when it is not connected. */
export function sendMessageOverRest(chatId: string, text: string): Promise<MessageView> {
  return http.post<MessageView>(`/api/chats/${chatId}/messages`, { text });
}
