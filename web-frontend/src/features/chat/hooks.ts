import { keepPreviousData, useInfiniteQuery, useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect } from 'react';
import type { ChatMessage, ChatView, Page } from '../../shared/types';
import { useCurrentUser } from '../auth/AuthProvider';
import { useChatSocket } from './ChatSocketProvider';
import { fetchChat, fetchChats, fetchMessages, fetchUnreadCount, markChatRead, sendMessageOverRest } from './chatsApi';
import { addMessage, addPending, markFailed, messagesKey, removeByClientId, type MessageCache } from './messageCache';

const HISTORY_PAGE_SIZE = 30;

export function useMyChats(page: number) {
  return useQuery({ queryKey: ['chats', page], queryFn: () => fetchChats(page), placeholderData: keepPreviousData });
}

export const UNREAD_KEY = ['unread'];

/** The number on the "My chats" badge. Kept fresh by the socket (see frameHandlers). */
export function useUnreadCount() {
  return useQuery({ queryKey: UNREAD_KEY, queryFn: fetchUnreadCount, staleTime: 30_000 });
}

/**
 * While a chat is on screen, everything in it is read: mark it when it opens and whenever a new
 * message shows up, then clear its count in the list and refresh the badge.
 */
export function useMarkChatRead(chatId: string, newestMessageId: string | undefined) {
  const queryClient = useQueryClient();
  useEffect(() => {
    if (!chatId) return;
    markChatRead(chatId).then(
      () => {
        queryClient.setQueriesData<Page<ChatView>>({ queryKey: ['chats'] }, (list) =>
          list ? { ...list, items: list.items.map((chat) => (chat.id === chatId ? { ...chat, unreadCount: 0 } : chat)) } : list,
        );
        void queryClient.invalidateQueries({ queryKey: UNREAD_KEY });
      },
      () => {},   // not being able to mark it read is no reason to bother anyone
    );
  }, [chatId, newestMessageId, queryClient]);
}

/** The chat's header: the listing, the other person, and whether new messages are allowed. */
export function useChat(chatId: string) {
  return useQuery({ queryKey: ['chat', chatId], queryFn: () => fetchChat(chatId) });
}

/** The messages, newest page first. Older pages are loaded on request (keyset paging by time). */
export function useChatMessages(chatId: string) {
  return useInfiniteQuery({
    queryKey: messagesKey(chatId),
    queryFn: async ({ pageParam }): Promise<ChatMessage[]> =>
      (await fetchMessages(chatId, pageParam, HISTORY_PAGE_SIZE)).map((message) => ({ ...message, state: 'sent' as const })),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (lastPage) =>
      lastPage.length >= HISTORY_PAGE_SIZE ? lastPage[lastPage.length - 1].createdAt : undefined,
  });
}

function newClientMessageId(): string {
  return `c-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;
}

/**
 * Sending shows the message at once, grey and "sending". When the server's copy comes back over
 * the socket (with the same client id) it becomes a normal message. If the socket is down the
 * message goes over REST instead.
 */
export function useSendMessage(chatId: string) {
  const queryClient = useQueryClient();
  const socket = useChatSocket();
  const me = useCurrentUser();

  const update = useCallback(
    (change: (cache: MessageCache) => MessageCache) =>
      queryClient.setQueryData<MessageCache>(messagesKey(chatId), (cache) => (cache ? change(cache) : cache)),
    [queryClient, chatId],
  );

  const send = useCallback(
    (text: string) => {
      const clientMessageId = newClientMessageId();
      update((cache) =>
        addPending(cache, {
          id: `pending-${clientMessageId}`,
          senderId: me.userId,
          text,
          createdAt: new Date().toISOString(),
          clientMessageId,
          state: 'sending',
        }),
      );

      if (socket.send({ type: 'SEND', chatId, clientMessageId, text })) {
        return;
      }
      sendMessageOverRest(chatId, text).then(
        (saved) => update((cache) => addMessage(cache, { ...saved, state: 'sent' }, clientMessageId)),
        (error: { code?: string }) => update((cache) => markFailed(cache, clientMessageId, error.code)),
      );
    },
    [chatId, me.userId, socket, update],
  );

  /** Try a failed message again: it is removed and sent as a new one. */
  const retry = useCallback(
    (failed: ChatMessage) => {
      if (failed.clientMessageId) {
        update((cache) => removeByClientId(cache, failed.clientMessageId!));
      }
      send(failed.text);
    },
    [send, update],
  );

  return { send, retry };
}
