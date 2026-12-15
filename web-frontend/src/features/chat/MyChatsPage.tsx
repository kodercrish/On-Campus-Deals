import { useState } from 'react';
import { Link, NavLink, Outlet, useMatch } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Pagination } from '../../shared/components/Pagination';
import { Spinner } from '../../shared/components/Spinner';
import { formatChatTime } from '../../shared/format';
import { useMyChats } from './hooks';

/** Every conversation the user is in, as buyer or seller, most recent first. The open one sits beside the list. */
export function MyChatsPage() {
  const [page, setPage] = useState(0);
  const chats = useMyChats(page);
  const open = useMatch('/chats/:chatId') !== null;

  return (
    <div className={`chats ${open ? 'thread-open' : ''}`.trim()}>
      <section className="chats-side" aria-label="Conversations">
        <div className="chats-side-head">
          <h1>My chats</h1>
        </div>

        {chats.isPending && <Spinner />}
        {chats.isError && <ErrorMessage error={chats.error} onRetry={() => void chats.refetch()} />}
        {chats.data &&
          (chats.data.items.length === 0 ? (
            <EmptyState title="No chats yet">
              Open a listing and choose "Chat with seller" to start one. <Link to="/">Browse listings</Link>
            </EmptyState>
          ) : (
            <>
              <ul className="chat-list">
                {chats.data.items.map((chat) => (
                  <li key={chat.id}>
                    <NavLink to={`/chats/${chat.id}`} className={({ isActive }) => (isActive ? 'active' : chat.unreadCount > 0 ? 'unread' : '')}>
                      <span className="chat-list-thumb">
                        <Avatar name={chat.otherUser.name} />
                        {chat.listing.thumbnailUrl && <img src={chat.listing.thumbnailUrl} alt="" loading="lazy" />}
                      </span>
                      <span className="chat-list-body">
                        <span className="chat-list-top">
                          <strong>{chat.otherUser.name}</strong>
                          {chat.lastMessageAt && <time dateTime={chat.lastMessageAt}>{formatChatTime(chat.lastMessageAt)}</time>}
                        </span>
                        <span className="chat-list-item">
                          {chat.listing.title}
                          {!chat.canSend && <span className="badge badge-sold">Closed</span>}
                        </span>
                        <span className="chat-list-bottom">
                          <span className="chat-preview">{chat.lastMessagePreview ?? 'No messages yet'}</span>
                          {chat.unreadCount > 0 && (
                            <span className="unread-count" aria-label={`${chat.unreadCount} unread`}>
                              {chat.unreadCount}
                            </span>
                          )}
                        </span>
                      </span>
                    </NavLink>
                  </li>
                ))}
              </ul>
              <Pagination page={chats.data.page} totalPages={chats.data.totalPages} onChange={setPage} />
            </>
          ))}
      </section>

      <main className="chats-main">
        <Outlet />
      </main>
    </div>
  );
}
