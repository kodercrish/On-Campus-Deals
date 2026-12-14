import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ChatSocket, socketUrl, type SocketEvent } from './ChatSocket';

/** A stand-in for the browser's WebSocket that the test controls. */
class FakeSocket {
  static all: FakeSocket[] = [];
  readyState = 0;
  sent: string[] = [];
  onopen?: () => void;
  onmessage?: (event: { data: string }) => void;
  onclose?: () => void;
  onerror?: () => void;

  constructor(readonly url: string) {
    FakeSocket.all.push(this);
  }

  send(data: string) {
    this.sent.push(data);
  }

  close() {
    this.readyState = 3;
    this.onclose?.();
  }

  // helpers for the test
  opened() {
    this.readyState = 1;
    this.onopen?.();
  }

  receive(data: unknown) {
    this.onmessage?.({ data: typeof data === 'string' ? data : JSON.stringify(data) });
  }

  dropped() {
    this.readyState = 3;
    this.onclose?.();
  }
}

function setUp() {
  const socket = new ChatSocket('ws://localhost/ws/chats', (url) => new FakeSocket(url) as unknown as WebSocket);
  const events: SocketEvent[] = [];
  socket.subscribe((event) => events.push(event));
  return { socket, events };
}

const latest = () => FakeSocket.all[FakeSocket.all.length - 1];
const kinds = (events: SocketEvent[]) => events.map((event) => event.kind);

describe('ChatSocket', () => {
  beforeEach(() => {
    FakeSocket.all = [];
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('connects to the address it was given', () => {
    const { socket } = setUp();

    socket.connect();

    expect(latest().url).toBe('ws://localhost/ws/chats');
  });

  it('says when it is open', () => {
    const { socket, events } = setUp();
    socket.connect();
    expect(socket.isOpen).toBe(false);

    latest().opened();

    expect(socket.isOpen).toBe(true);
    expect(kinds(events)).toEqual(['open']);
  });

  it('passes on frames from the server', () => {
    const { socket, events } = setUp();
    socket.connect();
    latest().opened();

    latest().receive({ type: 'MESSAGE', chatId: 'c1', message: { id: 'm1' }, clientMessageId: null });

    expect(events[1]).toMatchObject({ kind: 'frame', frame: { type: 'MESSAGE', chatId: 'c1' } });
  });

  it('ignores frames it does not understand', () => {
    const { socket, events } = setUp();
    socket.connect();
    latest().opened();

    latest().receive('not json');
    latest().receive({ type: 'SOMETHING_ELSE' });
    latest().receive('null');

    expect(kinds(events)).toEqual(['open']);
  });

  it('sends a frame as JSON when open, and says no when it is not', () => {
    const { socket } = setUp();
    const frame = { type: 'SEND' as const, chatId: 'c1', clientMessageId: 'x1', text: 'hello' };
    socket.connect();

    expect(socket.send(frame)).toBe(false);
    latest().opened();
    expect(socket.send(frame)).toBe(true);

    expect(JSON.parse(latest().sent[0])).toEqual(frame);
  });

  it('reconnects after a drop, waiting longer each time, and starts over once connected', () => {
    const { socket, events } = setUp();
    socket.connect();
    latest().opened();

    latest().dropped();
    vi.advanceTimersByTime(999);
    expect(FakeSocket.all).toHaveLength(1);
    vi.advanceTimersByTime(1);
    expect(FakeSocket.all).toHaveLength(2);       // after 1 s

    latest().dropped();
    vi.advanceTimersByTime(1999);
    expect(FakeSocket.all).toHaveLength(2);
    vi.advanceTimersByTime(1);
    expect(FakeSocket.all).toHaveLength(3);       // after 2 s

    latest().opened();                             // connected again: the waiting starts over
    expect(kinds(events)).toEqual(['open', 'closed', 'closed', 'reconnected']);
    latest().dropped();
    vi.advanceTimersByTime(1000);
    expect(FakeSocket.all).toHaveLength(4);
  });

  it('never waits longer than 30 seconds', () => {
    const { socket } = setUp();
    socket.connect();

    for (let i = 0; i < 10; i++) {
      latest().dropped();
      vi.advanceTimersByTime(30_000);
    }

    expect(FakeSocket.all).toHaveLength(11);   // it kept trying every 30 s at most
  });

  it('does not reconnect after it was closed on purpose', () => {
    const { socket } = setUp();
    socket.connect();
    latest().opened();

    socket.close();
    vi.advanceTimersByTime(60_000);

    expect(FakeSocket.all).toHaveLength(1);
    expect(socket.isOpen).toBe(false);
  });

  it('can be connected again after being closed', () => {
    const { socket } = setUp();
    socket.connect();
    socket.close();

    socket.connect();

    expect(FakeSocket.all).toHaveLength(2);
  });

  it('stops telling a listener once it has unsubscribed', () => {
    const { socket } = setUp();
    const listener = vi.fn();
    const stop = socket.subscribe(listener);
    socket.connect();
    stop();

    latest().opened();

    expect(listener).not.toHaveBeenCalled();
  });
});

describe('socketUrl', () => {
  it('uses ws for http pages and wss for https pages, on the same host', () => {
    expect(socketUrl({ protocol: 'http:', host: 'localhost:8080' })).toBe('ws://localhost:8080/ws/chats');
    expect(socketUrl({ protocol: 'https:', host: 'deals.campus.edu' })).toBe('wss://deals.campus.edu/ws/chats');
  });
});
