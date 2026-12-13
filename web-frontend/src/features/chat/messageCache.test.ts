import { describe, expect, it } from 'vitest';
import type { ChatMessage } from '../../shared/types';
import { addMessage, addPending, inReadingOrder, markFailed, removeByClientId, type MessageCache } from './messageCache';

function msg(id: string, overrides: Partial<ChatMessage> = {}): ChatMessage {
  return { id, senderId: 'asha', text: id, createdAt: '2026-01-01T10:00:00Z', state: 'sent', ...overrides };
}

const cacheOf = (...pages: ChatMessage[][]): MessageCache => ({
  pages,
  pageParams: pages.map((_, i) => (i === 0 ? undefined : `cursor-${i}`)),
});

describe('messageCache', () => {
  it('puts a new message first, since the cache is newest first', () => {
    const cache = cacheOf([msg('m2'), msg('m1')], [msg('m0')]);

    const next = addMessage(cache, msg('m3'), null);

    expect(next.pages[0].map((m) => m.id)).toEqual(['m3', 'm2', 'm1']);
    expect(next.pages[1].map((m) => m.id)).toEqual(['m0']);
  });

  it('does not change the cache it was given', () => {
    const cache = cacheOf([msg('m1')]);

    addMessage(cache, msg('m2'), null);

    expect(cache.pages[0]).toHaveLength(1);
  });

  it('ignores a message it already has', () => {
    const cache = cacheOf([msg('m1')]);

    expect(addMessage(cache, msg('m1'), null)).toBe(cache);
  });

  it('shows a message being sent right away', () => {
    const pending = msg('pending-c1', { clientMessageId: 'c1', state: 'sending' });

    const next = addPending(cacheOf([msg('m1')]), pending);

    expect(next.pages[0][0]).toEqual(pending);
  });

  it('replaces a message being sent by the one the server saved, in the same place', () => {
    const cache = cacheOf([msg('pending-c1', { clientMessageId: 'c1', state: 'sending', text: 'hi' }), msg('m1')]);

    const next = addMessage(cache, msg('real-1', { text: 'hi' }), 'c1');

    expect(next.pages[0].map((m) => [m.id, m.state])).toEqual([['real-1', 'sent'], ['m1', 'sent']]);
  });

  it('adds the message normally if it answers a client id it does not know', () => {
    const next = addMessage(cacheOf([msg('m1')]), msg('m2'), 'unknown-id');

    expect(next.pages[0].map((m) => m.id)).toEqual(['m2', 'm1']);
  });

  it('marks a message being sent as failed and remembers why', () => {
    const cache = cacheOf([msg('pending-c1', { clientMessageId: 'c1', state: 'sending' }), msg('m1')]);

    const next = markFailed(cache, 'c1', 'CHAT_CLOSED');

    expect(next.pages[0][0]).toMatchObject({ state: 'failed', errorCode: 'CHAT_CLOSED' });
    expect(next.pages[0][1].state).toBe('sent');
  });

  it('does not mark a message that was already sent as failed', () => {
    const cache = cacheOf([msg('m1', { clientMessageId: 'c1', state: 'sent' })]);

    expect(markFailed(cache, 'c1').pages[0][0].state).toBe('sent');
  });

  it('removes a message by its client id', () => {
    const cache = cacheOf([msg('pending-c1', { clientMessageId: 'c1', state: 'failed' }), msg('m1')]);

    expect(removeByClientId(cache, 'c1').pages[0].map((m) => m.id)).toEqual(['m1']);
  });

  it('starts a first page when the chat has no messages yet', () => {
    const next = addMessage(cacheOf(), msg('m1'), null);

    expect(next.pages).toEqual([[msg('m1')]]);
    expect(next.pageParams).toEqual([undefined]);
  });

  it('reads oldest first across pages', () => {
    const cache = cacheOf([msg('m3'), msg('m2')], [msg('m1'), msg('m0')]);

    expect(inReadingOrder(cache).map((m) => m.id)).toEqual(['m0', 'm1', 'm2', 'm3']);
    expect(inReadingOrder(undefined)).toEqual([]);
  });
});
