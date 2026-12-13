import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { describe, expect, it, vi, type Mock } from 'vitest';
import type { ServerFrame } from '../../shared/types';
import { ChatSocketProvider, useChatSocket } from './ChatSocketProvider';

// Stands in for the real socket, so the test can send frames and read what the provider did.
vi.mock('./ChatSocket', () => {
  class ChatSocket {
    static instances: ChatSocket[] = [];
    listeners = new Set<(event: unknown) => void>();
    connect = vi.fn();
    close = vi.fn();
    constructor(readonly url: string) {
      ChatSocket.instances.push(this);
    }
    subscribe(listener: (event: unknown) => void) {
      this.listeners.add(listener);
      return () => this.listeners.delete(listener);
    }
    emit(event: unknown) {
      this.listeners.forEach((listener) => listener(event));
    }
  }
  return { ChatSocket, socketUrl: () => 'ws://test/ws/chats' };
});

const { ChatSocket } = await import('./ChatSocket');

interface FakeSocket {
  url: string;
  connect: Mock;
  close: Mock;
  emit: (event: unknown) => void;
}

function setUp() {
  const client = new QueryClient();
  const view = render(
    <QueryClientProvider client={client}>
      <ChatSocketProvider>
        <p>app</p>
      </ChatSocketProvider>
    </QueryClientProvider>,
  );
  const socket = (ChatSocket as unknown as { instances: FakeSocket[] }).instances.at(-1)!;
  return { client, socket, ...view };
}

describe('ChatSocketProvider', () => {
  it('connects when the app opens and disconnects when it closes', () => {
    const { socket, unmount } = setUp();

    expect(socket.connect).toHaveBeenCalled();
    expect(socket.url).toBe('ws://test/ws/chats');
    unmount();
    expect(socket.close).toHaveBeenCalled();
  });

  it('puts what arrives into the cache', () => {
    const { client, socket } = setUp();
    client.setQueryData(['chat', 'chat-1', 'messages'], { pages: [[]], pageParams: [undefined] });
    const frame: ServerFrame = {
      type: 'MESSAGE',
      chatId: 'chat-1',
      message: { id: 'm1', senderId: 'u1', text: 'hi', createdAt: '2026-01-01T10:00:00Z' },
      clientMessageId: null,
    };

    socket.emit({ kind: 'frame', frame });

    const cache = client.getQueryData<{ pages: { id: string }[][] }>(['chat', 'chat-1', 'messages'])!;
    expect(cache.pages[0].map((m) => m.id)).toEqual(['m1']);
  });

  it('reloads chats from the server after the connection came back', () => {
    const { client, socket } = setUp();
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    socket.emit({ kind: 'reconnected' });

    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['chat'] });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['chats'] });
  });

  it('does not reload anything on the first connection', () => {
    const { client, socket } = setUp();
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    socket.emit({ kind: 'open' });

    expect(invalidate).not.toHaveBeenCalled();
  });
});

describe('useChatSocket', () => {
  it('complains when used outside the provider', () => {
    function Probe() {
      useChatSocket();
      return null;
    }
    const quiet = vi.spyOn(console, 'error').mockImplementation(() => {});

    expect(() => render(<Probe />)).toThrow('inside ChatSocketProvider');

    quiet.mockRestore();
  });
});
