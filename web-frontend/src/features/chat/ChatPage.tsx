import { Link, useParams } from 'react-router-dom';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Spinner } from '../../shared/components/Spinner';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useCurrentUser } from '../auth/AuthProvider';
import { MessageComposer } from './MessageComposer';
import { MessageList } from './MessageList';
import { useChat, useChatMessages, useSendMessage } from './hooks';
import { inReadingOrder } from './messageCache';

/** One conversation: the listing and the other person at the top, messages, and the box to write in. */
export function ChatPage() {
  const { chatId = '' } = useParams();
  const me = useCurrentUser();
  const chat = useChat(chatId);
  const messages = useChatMessages(chatId);
  const { send, retry } = useSendMessage(chatId);

  if (chat.isPending) return <Spinner />;
  if (chat.isError) return <ErrorMessage error={chat.error} onRetry={() => void chat.refetch()} />;

  const { listing, otherUser, canSend } = chat.data;

  return (
    <div className="chat-page">
      <header className="chat-header">
        <Link to={`/listings/${listing.id}`} className="chat-listing">
          {listing.thumbnailUrl && <img src={listing.thumbnailUrl} alt="" />}
          <span>
            <strong>{listing.title}</strong>
            <span className="muted small">Chat with {otherUser.name}</span>
          </span>
        </Link>
        {listing.status !== 'ACTIVE' && <StatusBadge status={listing.status} />}
      </header>

      {!canSend && (
        <p className="notice" role="status">
          This listing is no longer available. You can still read this chat, but not send new messages.
        </p>
      )}

      {messages.isPending && <Spinner label="Loading messages" />}
      {messages.isError && <ErrorMessage error={messages.error} onRetry={() => void messages.refetch()} />}
      {messages.data && (
        <MessageList
          messages={inReadingOrder(messages.data)}
          myId={me.userId}
          hasOlder={messages.hasNextPage}
          loadingOlder={messages.isFetchingNextPage}
          onLoadOlder={() => void messages.fetchNextPage()}
          onRetry={retry}
        />
      )}

      <MessageComposer disabled={!canSend} onSend={send} />
    </div>
  );
}
