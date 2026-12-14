import { useState } from 'react';
import { Link } from 'react-router-dom';
import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Pagination } from '../../shared/components/Pagination';
import { Spinner } from '../../shared/components/Spinner';
import { formatDateTime } from '../../shared/format';
import { useMyChats } from './hooks';

/** Every conversation the user is in, as buyer or seller, most recent first. */
export function MyChatsPage() {
  const [page, setPage] = useState(0);
  const chats = useMyChats(page);

  if (chats.isPending) return <Spinner />;
  if (chats.isError) return <ErrorMessage error={chats.error} onRetry={() => void chats.refetch()} />;

  return (
    <div>
      <h1>My chats</h1>
      {chats.data.items.length === 0 ? (
        <EmptyState title="No chats yet">
          Open a listing and choose "Chat with seller" to start one. <Link to="/">Browse listings</Link>
        </EmptyState>
      ) : (
        <ul className="chat-list">
          {chats.data.items.map((chat) => (
            <li key={chat.id}>
              <Link to={`/chats/${chat.id}`}>
                <div className="chat-list-photo">
                  {chat.listing.thumbnailUrl && <img src={chat.listing.thumbnailUrl} alt="" loading="lazy" />}
                </div>
                <div className="chat-list-body">
                  <strong>{chat.listing.title}</strong>
                  <span className="muted small">{chat.otherUser.name}</span>
                  <span className="chat-preview">{chat.lastMessagePreview ?? 'No messages yet'}</span>
                </div>
                <div className="chat-list-meta muted small">
                  {chat.lastMessageAt && <span>{formatDateTime(chat.lastMessageAt)}</span>}
                  {!chat.canSend && <span className="badge badge-sold">Closed</span>}
                </div>
              </Link>
            </li>
          ))}
        </ul>
      )}
      <Pagination page={chats.data.page} totalPages={chats.data.totalPages} onChange={setPage} />
    </div>
  );
}
