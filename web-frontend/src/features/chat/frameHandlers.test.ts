import { QueryClient } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { ChatMessage, ChatView, Page, ServerFrame } from '../../shared/types';
import { asha, ben, chatView, message } from '../../test/fixtures';
import { handleFrame } from './frameHandlers';
import { messagesKey, type MessageCache } from './messageCache';

const sent = (id: string, text = id): ChatMessage => ({ ...message({ id, text }), state: 'sent' });
const incoming = (overrides: Partial<Extract<ServerFrame, { type: 'MESSAGE' }>> = {}): ServerFrame => ({
  type: 'MESSAGE',
  chatId: 'chat-1',
  message: message({ id: 'm-new', text: 'see you at 5', createdAt: '2026-01-01T11:00:00Z' }),
  clientMessageId: null,
  ...overrides,
});

function chatList(items: ChatView[], page = 0): Page<ChatView> {
  return { items, page, size: 20, totalItems: items.length, totalPages: 1 };
}

describe('frameHandlers', () => {
  let client: QueryClient;

  beforeEach(() => {
    client = new QueryClient();
  });

  describe('MESSAGE', () => {
    it('adds the message to the open chat', () => {
      client.setQueryData<MessageCache>(messagesKey('chat-1'), { pages: [[sent('m1')]], pageParams: [undefined] });

      handleFrame(incoming(), client);

      const cache = client.getQueryData<MessageCache>(messagesKey('chat-1'))!;
      expect(cache.pages[0].map((m) => m.id)).toEqual(['m-new', 'm1']);
      expect(cache.pages[0][0].state).toBe('sent');
    });

    it('counts a message from the other person as unread, but not my own', () => {
      client.setQueryData(['chats', 0], chatList([chatView({ id: 'chat-1', unreadCount: 1 })]));

      handleFrame(incoming({ message: message({ id: 'theirs', senderId: ben.userId, text: 'hi' }) }), client);
      handleFrame(incoming({ message: message({ id: 'mine', senderId: asha.userId, text: 'ok' }) }), client);

      expect(client.getQueryData<Page<ChatView>>(['chats', 0])!.items[0].unreadCount).toBe(2);
    });

    it('leaves a chat that is not loaded alone', () => {
      handleFrame(incoming(), client);

      expect(client.getQueryData(messagesKey('chat-1'))).toBeUndefined();
    });

    it('turns the sender\'s "sending" bubble into the saved message', () => {
      const pending: ChatMessage = { ...message({ id: 'pending-c-1', text: 'see you at 5' }), clientMessageId: 'c-1', state: 'sending' };
      client.setQueryData<MessageCache>(messagesKey('chat-1'), { pages: [[pending]], pageParams: [undefined] });

      handleFrame(incoming({ clientMessageId: 'c-1' }), client);

      const cache = client.getQueryData<MessageCache>(messagesKey('chat-1'))!;
      expect(cache.pages[0]).toHaveLength(1);
      expect(cache.pages[0][0]).toMatchObject({ id: 'm-new', state: 'sent' });
    });

    it('shows the newest message in "My chats" and moves that chat to the top', () => {
      const other = chatView({ id: 'chat-2', lastMessagePreview: 'old news' });
      const target = chatView({ id: 'chat-1', lastMessagePreview: 'Is it available?' });
      client.setQueryData(['chats', 0], chatList([other, target]));

      handleFrame(incoming(), client);

      const list = client.getQueryData<Page<ChatView>>(['chats', 0])!;
      expect(list.items.map((c) => c.id)).toEqual(['chat-1', 'chat-2']);
      expect(list.items[0]).toMatchObject({ lastMessagePreview: 'see you at 5', lastMessageAt: '2026-01-01T11:00:00Z' });
    });

    it('updates a chat on a later page without moving it', () => {
      client.setQueryData(['chats', 1], chatList([chatView({ id: 'chat-2' }), chatView({ id: 'chat-1' })], 1));

      handleFrame(incoming(), client);

      const list = client.getQueryData<Page<ChatView>>(['chats', 1])!;
      expect(list.items.map((c) => c.id)).toEqual(['chat-2', 'chat-1']);
      expect(list.items[1].lastMessagePreview).toBe('see you at 5');
    });

    it('asks the server for the list when the message is from a chat it has not seen', () => {
      client.setQueryData(['chats', 0], chatList([chatView({ id: 'chat-2' })]));
      const invalidate = vi.spyOn(client, 'invalidateQueries');

      handleFrame(incoming({ chatId: 'chat-brand-new' }), client);

      expect(invalidate).toHaveBeenCalledWith({ queryKey: ['chats'] });
    });

    it('cuts a very long preview', () => {
      client.setQueryData(['chats', 0], chatList([chatView({ id: 'chat-1' })]));

      handleFrame(incoming({ message: message({ id: 'long', text: 'x'.repeat(500) }) }), client);

      expect(client.getQueryData<Page<ChatView>>(['chats', 0])!.items[0].lastMessagePreview).toHaveLength(200);
    });
  });

  describe('ERROR', () => {
    const pending: ChatMessage = { ...message({ id: 'pending-c-9' }), clientMessageId: 'c-9', state: 'sending' };

    it('marks the message that was refused as failed', () => {
      client.setQueryData<MessageCache>(messagesKey('chat-1'), { pages: [[pending, sent('m1')]], pageParams: [undefined] });

      handleFrame({ type: 'ERROR', code: 'INVALID_MESSAGE', message: 'bad', clientMessageId: 'c-9' }, client);

      const cache = client.getQueryData<MessageCache>(messagesKey('chat-1'))!;
      expect(cache.pages[0][0]).toMatchObject({ state: 'failed', errorCode: 'INVALID_MESSAGE' });
      expect(cache.pages[0][1].state).toBe('sent');
    });

    it('refreshes the chat header and list when the chat has just closed, but not the messages', () => {
      client.setQueryData(['chat', 'chat-1'], chatView());
      client.setQueryData(['chats', 0], chatList([chatView()]));
      client.setQueryData<MessageCache>(messagesKey('chat-1'), { pages: [[pending]], pageParams: [undefined] });

      handleFrame({ type: 'ERROR', code: 'CHAT_CLOSED', message: 'closed', clientMessageId: 'c-9' }, client);

      expect(client.getQueryState(['chat', 'chat-1'])?.isInvalidated).toBe(true);
      expect(client.getQueryState(['chats', 0])?.isInvalidated).toBe(true);
      // Reloading the messages would wipe the message that just failed.
      expect(client.getQueryState(messagesKey('chat-1'))?.isInvalidated).toBe(false);
    });

    it('does nothing else for an error that is not about one of our messages', () => {
      const invalidate = vi.spyOn(client, 'invalidateQueries');

      handleFrame({ type: 'ERROR', code: 'UNKNOWN_FRAME', message: '?', clientMessageId: null }, client);

      expect(invalidate).not.toHaveBeenCalled();
    });
  });
});
