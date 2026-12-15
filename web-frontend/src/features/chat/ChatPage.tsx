import { Link, useParams } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { Spinner } from '../../shared/components/Spinner';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useCurrentUser } from '../auth/AuthProvider';
import { MessageComposer } from './MessageComposer';
import { MessageList } from './MessageList';
import { QuickReplies } from './QuickReplies';
import { useChat, useChatMessages, useMarkChatRead, useSendMessage } from './hooks';
import { inReadingOrder } from './messageCache';

const STARTERS = ['Is this still available?', "What's the lowest you can do?", 'Can we meet near the main gate?', 'Can you send more photos?'];
const ANSWERS = ['Yes, still available', 'Sounds good 👍', 'Where should we meet?', 'Thanks!'];

/** One conversation: the person and the listing at the top, messages, and the box to write in. */
export function ChatPage() {
  const { chatId = '' } = useParams();
  const me = useCurrentUser();
  const chat = useChat(chatId);
  const messages = useChatMessages(chatId);
  const { send, retry } = useSendMessage(chatId);
  const newestId = messages.data?.pages[0]?.[0]?.id;
  useMarkChatRead(chat.isSuccess ? chatId : '', newestId);

  if (chat.isPending) return <Spinner />;
  if (chat.isError) return <ErrorMessage error={chat.error} onRetry={() => void chat.refetch()} />;

  const { listing, otherUser, canSend } = chat.data;
  const ordered = messages.data ? inReadingOrder(messages.data) : [];
  const last = ordered[ordered.length - 1];

  // Starters when nobody has said anything yet; polite answers when the other person spoke last.
  let replies: string[] = [];
  if (canSend && messages.data) {
    if (ordered.length === 0) replies = STARTERS;
    else if (last.senderId !== me.userId && last.state === 'sent') replies = ANSWERS;
  }

  return (
    <div className="chat-page">
      <header className="chat-header">
        <Link to="/chats" className="btn btn-link chat-back" aria-label="Back to all chats">
          <Icon name="back" size={20} />
        </Link>
        <Avatar name={otherUser.name} large />
        <div className="chat-header-person">
          <strong>{otherUser.name}</strong>
          <span className="muted small">About this listing</span>
        </div>
        <Link to={`/listings/${listing.id}`} className="chat-listing">
          {listing.thumbnailUrl ? <img src={listing.thumbnailUrl} alt="" /> : <span className="chat-listing-noimg" />}
          <span>
            <strong>{listing.title}</strong>
            {listing.status !== 'ACTIVE' && <StatusBadge status={listing.status} />}
          </span>
        </Link>
      </header>

      {!canSend && (
        <p className="notice chat-notice" role="status">
          This listing is no longer available. You can still read this chat, but not send new messages.
        </p>
      )}

      {messages.isPending && <Spinner label="Loading messages" />}
      {messages.isError && <ErrorMessage error={messages.error} onRetry={() => void messages.refetch()} />}
      {messages.data && (
        <MessageList
          messages={ordered}
          myId={me.userId}
          hasOlder={messages.hasNextPage}
          loadingOlder={messages.isFetchingNextPage}
          onLoadOlder={() => void messages.fetchNextPage()}
          onRetry={retry}
        />
      )}

      <QuickReplies replies={replies} onPick={send} />
      <MessageComposer disabled={!canSend} onSend={send} />
    </div>
  );
}
