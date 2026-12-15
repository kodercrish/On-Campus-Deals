import type { QueryClient } from '@tanstack/react-query';
import type { ChatMessage, ChatView, Page, ServerFrame } from '../../shared/types';
import { addMessage, markFailed, messagesKey, type MessageCache } from './messageCache';

type FrameOf<T extends ServerFrame['type']> = Extract<ServerFrame, { type: T }>;

const PREVIEW_LENGTH = 200;

/** What to do with each kind of frame from the server. A new frame type is a new entry here. */
export const frameHandlers: { [T in ServerFrame['type']]: (frame: FrameOf<T>, queryClient: QueryClient) => void } = {
  MESSAGE: onMessage,
  ERROR: onError,
};

export function handleFrame(frame: ServerFrame, queryClient: QueryClient): void {
  const handler = frameHandlers[frame.type] as (frame: ServerFrame, queryClient: QueryClient) => void;
  handler(frame, queryClient);
}

/**
 * A message arrived. Write it straight into the cache: the open chat and "My chats" both read
 * from there, so both update by themselves.
 */
function onMessage(frame: FrameOf<'MESSAGE'>, queryClient: QueryClient): void {
  const message: ChatMessage = { ...frame.message, state: 'sent' };

  // Only if this chat's messages are loaded; otherwise they are fetched when it is opened.
  queryClient.setQueryData<MessageCache>(messagesKey(frame.chatId), (cache) =>
    cache ? addMessage(cache, message, frame.clientMessageId) : cache,
  );

  let listed = false;
  queryClient.setQueriesData<Page<ChatView>>({ queryKey: ['chats'] }, (list) => {
    const index = list?.items.findIndex((chat) => chat.id === frame.chatId) ?? -1;
    if (!list || index === -1) {
      return list;
    }
    listed = true;
    const chat = list.items[index];
    const fromThem = message.senderId === chat.otherUser.userId;
    const updated: ChatView = {
      ...chat,
      lastMessagePreview: message.text.slice(0, PREVIEW_LENGTH),
      lastMessageAt: message.createdAt,
      // The open chat marks itself read right after, which sets this back to 0.
      unreadCount: fromThem ? chat.unreadCount + 1 : chat.unreadCount,
    };
    // On the first page the chat with the newest message goes to the top.
    const items =
      list.page === 0
        ? [updated, ...list.items.filter((_, i) => i !== index)]
        : list.items.map((chat, i) => (i === index ? updated : chat));
    return { ...list, items };
  });
  if (!listed) {
    // A chat we have not seen yet (someone just wrote to us): ask the server for the list.
    void queryClient.invalidateQueries({ queryKey: ['chats'] });
  }
  void queryClient.invalidateQueries({ queryKey: ['unread'] });
}

/** The server refused a message. Mark it as failed on screen, and refresh if the chat just closed. */
function onError(frame: FrameOf<'ERROR'>, queryClient: QueryClient): void {
  if (frame.clientMessageId) {
    const clientMessageId = frame.clientMessageId;
    queryClient.setQueriesData<MessageCache>(
      { predicate: (query) => query.queryKey[0] === 'chat' && query.queryKey[2] === 'messages' },
      (cache) => (cache ? markFailed(cache, clientMessageId, frame.code) : cache),
    );
  }
  if (frame.code === 'CHAT_CLOSED') {
    // The listing was sold or removed: the chat header and the list must now say "no new messages".
    // The messages are left alone, or reloading them would wipe the message that just failed.
    void queryClient.invalidateQueries({
      predicate: (query) => query.queryKey[0] === 'chat' && query.queryKey[2] !== 'messages',
    });
    void queryClient.invalidateQueries({ queryKey: ['chats'] });
  }
}
