import { useState, type FormEvent, type KeyboardEvent } from 'react';
import { Button } from '../../shared/components/Button';
import { MAX_MESSAGE_LENGTH } from '../../shared/constants';

interface MessageComposerProps {
  disabled: boolean;
  onSend: (text: string) => void;
}

/** The box at the bottom of a chat. Enter sends, Shift+Enter starts a new line. */
export function MessageComposer({ disabled, onSend }: MessageComposerProps) {
  const [text, setText] = useState('');

  function send() {
    const trimmed = text.trim();
    if (!trimmed || disabled) return;
    onSend(trimmed);
    setText('');
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    send();
  }

  function onKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      send();
    }
  }

  const nearLimit = text.length > MAX_MESSAGE_LENGTH - 200;

  return (
    <form className="composer" onSubmit={submit}>
      <textarea
        aria-label="Message"
        rows={2}
        maxLength={MAX_MESSAGE_LENGTH}
        placeholder={disabled ? 'This chat is read-only' : 'Write a message…'}
        value={text}
        disabled={disabled}
        onChange={(event) => setText(event.target.value)}
        onKeyDown={onKeyDown}
      />
      {nearLimit && <span className="muted small">{text.length}/{MAX_MESSAGE_LENGTH}</span>}
      <Button type="submit" variant="primary" disabled={disabled || !text.trim()}>
        Send
      </Button>
    </form>
  );
}
