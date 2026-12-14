import { Fragment, useEffect, useRef } from 'react';
import { Button } from '../../shared/components/Button';
import { formatClock, formatDayLabel, isSameDay } from '../../shared/format';
import type { ChatMessage } from '../../shared/types';

interface MessageListProps {
  /** Oldest first. */
  messages: ChatMessage[];
  myId: string;
  hasOlder: boolean;
  loadingOlder: boolean;
  onLoadOlder: () => void;
  onRetry: (message: ChatMessage) => void;
}

export function MessageList({ messages, myId, hasOlder, loadingOlder, onLoadOlder, onRetry }: MessageListProps) {
  const end = useRef<HTMLDivElement>(null);
  const newest = messages[messages.length - 1]?.id;

  // Show the newest message when one arrives or is sent.
  useEffect(() => {
    end.current?.scrollIntoView?.({ block: 'end' });
  }, [newest]);

  return (
    <div className="messages">
      {hasOlder && (
        <Button variant="link" disabled={loadingOlder} onClick={onLoadOlder}>
          {loadingOlder ? 'Loading…' : 'Load older messages'}
        </Button>
      )}
      {messages.length === 0 && (
        <p className="muted" style={{ textAlign: 'center', margin: 'auto' }}>
          No messages yet. Say hello!
        </p>
      )}
      <ol aria-live="polite">
        {messages.map((message, index) => {
          const before = messages[index - 1];
          const newDay = !before || !isSameDay(before.createdAt, message.createdAt);
          const grouped = !newDay && before?.senderId === message.senderId;
          return (
            <Fragment key={message.id}>
              {newDay && (
                <li role="separator" className="day-divider">
                  {formatDayLabel(message.createdAt)}
                </li>
              )}
              <li
                className={`message ${message.senderId === myId ? 'mine' : 'theirs'} ${message.state} ${grouped ? 'grouped' : ''}`.trim()}
              >
                <p>{message.text}</p>
                <span className="message-meta">
                  {message.state === 'sending' && 'Sending…'}
                  {message.state === 'sent' && formatClock(message.createdAt)}
                  {message.state === 'failed' && (
                    <>
                      Not sent.{' '}
                      <Button variant="link" onClick={() => onRetry(message)}>
                        Try again
                      </Button>
                    </>
                  )}
                </span>
              </li>
            </Fragment>
          );
        })}
      </ol>
      <div ref={end} />
    </div>
  );
}
