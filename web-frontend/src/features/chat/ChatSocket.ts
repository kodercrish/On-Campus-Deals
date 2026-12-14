import type { SendFrame, ServerFrame } from '../../shared/types';

export type SocketEvent =
  | { kind: 'frame'; frame: ServerFrame }
  | { kind: 'open' }
  | { kind: 'reconnected' }
  | { kind: 'closed' };

type Listener = (event: SocketEvent) => void;

const OPEN = 1;   // WebSocket.OPEN
const FIRST_DELAY_MS = 1000;
const MAX_DELAY_MS = 30_000;

/** ws://host/ws/chats, or wss:// when the page is https. Same host as the page: it goes through the gateway. */
export function socketUrl(location: Pick<Location, 'protocol' | 'host'> = window.location): string {
  return `${location.protocol === 'https:' ? 'wss:' : 'ws:'}//${location.host}/ws/chats`;
}

/**
 * One WebSocket per browser tab, shared by every chat. Screens listen to it with
 * {@link subscribe}. If the connection drops it reconnects by itself, waiting 1 s, 2 s, 4 s ...
 * up to 30 s between tries. Nothing is lost while it is down: the history comes from the server.
 */
export class ChatSocket {
  private socket?: WebSocket;
  private readonly listeners = new Set<Listener>();
  private retryTimer?: ReturnType<typeof setTimeout>;
  private failures = 0;
  private wanted = false;
  private everOpened = false;

  constructor(
    private readonly url: string,
    private readonly createSocket: (url: string) => WebSocket = (address) => new WebSocket(address),
  ) {}

  get isOpen(): boolean {
    return this.socket?.readyState === OPEN;
  }

  connect(): void {
    this.wanted = true;
    if (!this.socket) {
      this.open();
    }
  }

  close(): void {
    this.wanted = false;
    clearTimeout(this.retryTimer);
    this.socket?.close();
    this.socket = undefined;
  }

  /** Returns a function that stops listening again. */
  subscribe(listener: Listener): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  /** False if the socket is not open right now; the caller can fall back to REST. */
  send(frame: SendFrame): boolean {
    if (!this.isOpen) {
      return false;
    }
    this.socket!.send(JSON.stringify(frame));
    return true;
  }

  private open(): void {
    const socket = this.createSocket(this.url);
    this.socket = socket;

    socket.onopen = () => {
      const reconnected = this.everOpened;
      this.everOpened = true;
      this.failures = 0;
      this.emit({ kind: reconnected ? 'reconnected' : 'open' });
    };

    socket.onmessage = (event: MessageEvent<string>) => {
      const frame = parseFrame(event.data);
      if (frame) {
        this.emit({ kind: 'frame', frame });
      }
    };

    socket.onclose = () => {
      if (this.socket !== socket) {
        return;   // an old socket that was replaced or closed on purpose
      }
      this.socket = undefined;
      this.emit({ kind: 'closed' });
      if (this.wanted) {
        this.scheduleReconnect();
      }
    };

    socket.onerror = () => socket.close();   // onclose follows and does the rest
  }

  private scheduleReconnect(): void {
    const delay = Math.min(FIRST_DELAY_MS * 2 ** this.failures, MAX_DELAY_MS);
    this.failures += 1;
    this.retryTimer = setTimeout(() => {
      if (this.wanted && !this.socket) {
        this.open();
      }
    }, delay);
  }

  private emit(event: SocketEvent): void {
    this.listeners.forEach((listener) => listener(event));
  }
}

function parseFrame(data: string): ServerFrame | null {
  try {
    const frame = JSON.parse(data);
    return frame && (frame.type === 'MESSAGE' || frame.type === 'ERROR') ? (frame as ServerFrame) : null;
  } catch {
    return null;
  }
}
