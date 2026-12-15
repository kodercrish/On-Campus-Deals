import { useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { Icon } from '../../shared/components/Icon';
import type { ChatView, Page } from '../../shared/types';
import { useCurrentUser } from '../auth/AuthProvider';
import { useChatSocket } from './ChatSocketProvider';
import { fetchChat } from './chatsApi';

const SHOW_FOR_MS = 6000;
const MAX_SHOWN = 3;

interface Toast {
  key: string;
  chatId: string;
  /** Null until we know who wrote. */
  from: string | null;
  text: string;
}

/** The name of the other person in a chat, if "My chats" has been loaded. */
function nameFor(chatId: string, lists: [unknown, Page<ChatView> | undefined][]): string | null {
  for (const [, list] of lists) {
    const chat = list?.items.find((c) => c.id === chatId);
    if (chat) return chat.otherUser.name;
  }
  return null;
}

/**
 * A small pop-up in the corner when a message arrives in a chat that is not open on screen.
 * Clicking it opens the chat. It goes away by itself after a few seconds.
 */
export function NewMessageToasts() {
  const socket = useChatSocket();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const me = useCurrentUser();
  const { pathname } = useLocation();
  const [toasts, setToasts] = useState<Toast[]>([]);

  useEffect(
    () =>
      socket.subscribe((event) => {
        if (event.kind !== 'frame' || event.frame.type !== 'MESSAGE') return;
        const { chatId, message } = event.frame;
        if (message.senderId === me.userId || pathname === `/chats/${chatId}`) return;
        const toast: Toast = {
          key: message.id,
          chatId,
          from: nameFor(chatId, queryClient.getQueriesData<Page<ChatView>>({ queryKey: ['chats'] })),
          text: message.text,
        };
        setToasts((current) => [...current.filter((t) => t.chatId !== chatId), toast].slice(-MAX_SHOWN));
        if (!toast.from) {
          // Not in "My chats" yet (it has not been opened, or it is a new chat): ask who it is.
          queryClient.fetchQuery({ queryKey: ['chat', chatId], queryFn: () => fetchChat(chatId) }).then(
            (chat) =>
              setToasts((current) => current.map((t) => (t.key === toast.key ? { ...t, from: chat.otherUser.name } : t))),
            () => {},
          );
        }
        setTimeout(() => setToasts((current) => current.filter((t) => t.key !== toast.key)), SHOW_FOR_MS);
      }),
    [socket, queryClient, me.userId, pathname],
  );

  function open(toast: Toast) {
    setToasts((current) => current.filter((t) => t.key !== toast.key));
    navigate(`/chats/${toast.chatId}`);
  }

  if (toasts.length === 0) return null;
  return (
    <div className="toasts" aria-live="polite">
      {toasts.map((toast) => (
        <div key={toast.key} className="toast" role="status">
          <button type="button" className="toast-body" onClick={() => open(toast)}>
            {toast.from ? <Avatar name={toast.from} /> : <Icon name="chat" size={22} />}
            <span>
              <strong>{toast.from ?? 'New message'}</strong>
              <span className="toast-text">{toast.text}</span>
            </span>
          </button>
          <button
            type="button"
            className="toast-close"
            aria-label="Dismiss"
            onClick={() => setToasts((current) => current.filter((t) => t.key !== toast.key))}
          >
            <Icon name="close" size={14} />
          </button>
        </div>
      ))}
    </div>
  );
}
