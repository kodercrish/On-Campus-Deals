import { useQueryClient } from '@tanstack/react-query';
import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { ChatSocket, socketUrl } from './ChatSocket';
import { handleFrame } from './frameHandlers';

export const ChatSocketContext = createContext<ChatSocket | null>(null);

/**
 * Opens the one socket of this tab once the user is signed in, and feeds what arrives into the
 * query cache. After a lost connection comes back, chats are reloaded from the server, since the
 * database (not the socket) is where messages are kept.
 */
export function ChatSocketProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [socket] = useState(() => new ChatSocket(socketUrl()));

  useEffect(() => {
    const stopListening = socket.subscribe((event) => {
      if (event.kind === 'frame') {
        handleFrame(event.frame, queryClient);
      } else if (event.kind === 'reconnected') {
        void queryClient.invalidateQueries({ queryKey: ['chat'] });
        void queryClient.invalidateQueries({ queryKey: ['chats'] });
      }
    });
    socket.connect();
    return () => {
      stopListening();
      socket.close();
    };
  }, [socket, queryClient]);

  return <ChatSocketContext.Provider value={socket}>{children}</ChatSocketContext.Provider>;
}

export function useChatSocket(): ChatSocket {
  const socket = useContext(ChatSocketContext);
  if (!socket) {
    throw new Error('useChatSocket must be used inside ChatSocketProvider');
  }
  return socket;
}
