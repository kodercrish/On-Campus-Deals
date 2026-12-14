import { Icon } from '../../shared/components/Icon';

/** The right-hand side of /chats when no conversation is open. */
export function ChatPlaceholder() {
  return (
    <div className="chat-placeholder">
      <Icon name="chat" size={56} />
      <h2>Pick a conversation</h2>
      <p>Your messages with buyers and sellers show up here.</p>
    </div>
  );
}
