import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { ServerFrame } from '../../shared/types';
import { asha, ben, chatView, message } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import { AuthProvider } from '../auth/AuthProvider';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import * as authApi from '../auth/authApi';
import * as chatsApi from './chatsApi';
import type { ChatSocket } from './ChatSocket';
import { ChatSocketContext } from './ChatSocketProvider';
import { NewMessageToasts } from './NewMessageToasts';

vi.mock('../auth/authApi');
vi.mock('./chatsApi');

type Listener = Parameters<ChatSocket['subscribe']>[0];

function Where() {
  return <span data-testid="where">{useLocation().pathname}</span>;
}

function setUp(route = '/') {
  let listener: Listener = () => {};
  const socket = { subscribe: vi.fn((l: Listener) => ((listener = l), () => {})) };
  const result = renderWithProviders(
    <AuthProvider>
      <ChatSocketContext.Provider value={socket as unknown as ChatSocket}>
        <Routes>
          <Route element={<ProtectedRoute />}>
            <Route path="*" element={<><NewMessageToasts /><Where /></>} />
          </Route>
        </Routes>
      </ChatSocketContext.Provider>
    </AuthProvider>,
    { route },
  );
  result.client.setQueryData(['chats', 0], { items: [chatView({ id: 'chat-1' })], page: 0, size: 20, totalItems: 1, totalPages: 1 });
  const arrive = (frame: ServerFrame) => act(() => listener({ kind: 'frame', frame }));
  return { ...result, arrive };
}

type MessageFrame = Extract<ServerFrame, { type: 'MESSAGE' }>;

const fromBen = (chatId = 'chat-1'): MessageFrame => ({
  type: 'MESSAGE',
  chatId,
  message: message({ id: `m-${chatId}`, senderId: ben.userId, text: 'Still available?' }),
  clientMessageId: null,
});

describe('NewMessageToasts', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);
  });

  it('pops up a new message with who sent it, and opens the chat when clicked', async () => {
    const { arrive } = setUp('/');
    await screen.findByTestId('where');
    await vi.waitFor(() => expect(authApi.fetchMe).toHaveBeenCalled());

    arrive(fromBen());

    const toast = await screen.findByRole('status');
    expect(toast).toHaveTextContent('Ben');
    expect(toast).toHaveTextContent('Still available?');
    await userEvent.click(screen.getByRole('button', { name: /Still available\?/ }));
    expect(screen.getByTestId('where')).toHaveTextContent('/chats/chat-1');
  });

  it('stays quiet for my own messages and for the chat that is already open', async () => {
    const { arrive } = setUp('/chats/chat-1');
    await screen.findByTestId('where');

    arrive(fromBen('chat-1'));
    arrive({ ...fromBen('chat-2'), message: message({ id: 'mine', senderId: asha.userId, text: 'hi' }) });

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('can be dismissed', async () => {
    const { arrive } = setUp('/');
    await screen.findByTestId('where');

    arrive(fromBen());
    await userEvent.click(await screen.findByRole('button', { name: 'Dismiss' }));

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('finds out who wrote when that chat is not in the list yet', async () => {
    vi.mocked(chatsApi.fetchChat).mockResolvedValue(chatView({ id: 'chat-9', otherUser: { userId: 'u9', name: 'Carol' } }));
    const { arrive } = setUp('/');
    await screen.findByTestId('where');

    arrive(fromBen('chat-9'));

    expect(await screen.findByText('Carol')).toBeInTheDocument();
    expect(chatsApi.fetchChat).toHaveBeenCalledWith('chat-9');
  });
});
