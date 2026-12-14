import { useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { Icon } from '../../shared/components/Icon';
import { MAX_MESSAGE_LENGTH } from '../../shared/constants';

interface MessageComposerProps {
  disabled: boolean;
  onSend: (text: string) => void;
}

/** The box at the bottom of a chat. Enter sends, Shift+Enter starts a new line. */
export function MessageComposer({ disabled, onSend }: MessageComposerProps) {
  const [text, setText] = useState('');
  const box = useRef<HTMLTextAreaElement>(null);

  function send() {
    const trimmed = text.trim();
    if (!trimmed || disabled) return;
    onSend(trimmed);
    setText('');
    if (box.current) box.current.style.height = '';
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

  // The box grows with what is typed, up to the limit set in the stylesheet.
  function grow(element: HTMLTextAreaElement) {
    element.style.height = 'auto';
    element.style.height = `${element.scrollHeight}px`;
  }

  const nearLimit = text.length > MAX_MESSAGE_LENGTH - 200;

  return (
    <form className="composer" onSubmit={submit}>
      <textarea
        ref={box}
        aria-label="Message"
        rows={1}
        maxLength={MAX_MESSAGE_LENGTH}
        placeholder={disabled ? 'This chat is read-only' : 'Write a message…'}
        value={text}
        disabled={disabled}
        onChange={(event) => {
          setText(event.target.value);
          grow(event.target);
        }}
        onKeyDown={onKeyDown}
      />
      {nearLimit && (
        <span className="counter muted small">
          {text.length}/{MAX_MESSAGE_LENGTH}
        </span>
      )}
      <button type="submit" className="send-button" aria-label="Send" disabled={disabled || !text.trim()}>
        <Icon name="send" size={18} />
      </button>
    </form>
  );
}
