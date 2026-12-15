import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { asha, ben, chatView, message } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import { AuthProvider } from '../auth/AuthProvider';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import * as authApi from '../auth/authApi';
import type { ChatSocket } from './ChatSocket';
import { ChatSocketContext } from './ChatSocketProvider';
import { ChatPage } from './ChatPage';
import * as chatsApi from './chatsApi';
import { handleFrame } from './frameHandlers';

vi.mock('../auth/authApi');
vi.mock('./chatsApi');

const socket = { send: vi.fn(), subscribe: vi.fn(() => () => {}), isOpen: true };

function renderChat() {
  return renderWithProviders(
    <AuthProvider>
      <ChatSocketContext.Provider value={socket as unknown as ChatSocket}>
        <Routes>
          <Route element={<ProtectedRoute />}>
            <Route path="/chats/:chatId" element={<ChatPage />} />
          </Route>
        </Routes>
      </ChatSocketContext.Provider>
    </AuthProvider>,
    { route: '/chats/chat-1' },
  );
}

// The server sends the newest message first.
const history = [
  message({ id: 'm2', senderId: ben.userId, text: 'Yes, come by at 5', createdAt: '2026-01-01T10:06:00Z' }),
  message({ id: 'm1', senderId: asha.userId, text: 'Is it available?', createdAt: '2026-01-01T10:05:00Z' }),
];

async function typeAndSend(text: string) {
  await userEvent.type(await screen.findByLabelText('Message'), `${text}{Enter}`);
}

describe('ChatPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(chatsApi.markChatRead).mockResolvedValue();
    vi.mocked(chatsApi.fetchUnreadCount).mockResolvedValue(0);
    socket.send.mockReturnValue(true);
    socket.subscribe.mockReturnValue(() => {});
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);
    vi.mocked(chatsApi.fetchChat).mockResolvedValue(chatView());
    vi.mocked(chatsApi.fetchMessages).mockResolvedValue(history);
  });

  it('shows the listing, the other person and the messages, oldest at the top', async () => {
    renderChat();

    expect(await screen.findByText('Physics book')).toBeInTheDocument();
    expect(screen.getByText('Ben')).toBeInTheDocument();
    const items = await screen.findAllByRole('listitem');
    expect(items.map((item) => item.textContent)).toEqual([
      expect.stringContaining('Is it available?'),
      expect.stringContaining('Yes, come by at 5'),
    ]);
    expect(items[0]).toHaveClass('mine');
    expect(items[1]).toHaveClass('theirs');
  });

  it('is read-only, with a notice, when the listing is no longer available', async () => {
    vi.mocked(chatsApi.fetchChat).mockResolvedValue(
      chatView({ canSend: false, listing: { id: 'listing-1', title: 'Physics book', thumbnailUrl: null, status: 'SOLD' } }),
    );

    renderChat();

    expect(await screen.findByText(/You can still read this chat, but not send new messages/)).toBeInTheDocument();
    expect(screen.getByLabelText('Message')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Send' })).toBeDisabled();
    expect(await screen.findByText('Is it available?')).toBeInTheDocument();   // still readable
  });

  it('sends over the socket and shows the message as "sending" at once', async () => {
    renderChat();
    await screen.findByText('Is it available?');

    await typeAndSend('See you there');

    expect(socket.send).toHaveBeenCalledWith({
      type: 'SEND',
      chatId: 'chat-1',
      clientMessageId: expect.stringMatching(/^c-/),
      text: 'See you there',
    });
    expect(screen.getByText('See you there').closest('li')).toHaveClass('sending');
    expect(screen.getByText('Sending…')).toBeInTheDocument();
    expect(screen.getByLabelText('Message')).toHaveValue('');
  });

  it('turns the "sending" message into a sent one when the server confirms it', async () => {
    const { client } = renderChat();
    await screen.findByText('Is it available?');
    await typeAndSend('See you there');
    const clientMessageId = socket.send.mock.calls[0][0].clientMessageId;

    act(() =>
      handleFrame(
        {
          type: 'MESSAGE',
          chatId: 'chat-1',
          message: message({ id: 'm3', text: 'See you there', createdAt: '2026-01-01T10:07:00Z' }),
          clientMessageId,
        },
        client,
      ),
    );

    await vi.waitFor(() => expect(screen.queryByText('Sending…')).not.toBeInTheDocument());
    expect(screen.getAllByText('See you there')).toHaveLength(1);
    expect(screen.getByText('See you there').closest('li')).toHaveClass('sent');
  });

  it('shows a message from the other person as soon as it arrives', async () => {
    const { client } = renderChat();
    await screen.findByText('Is it available?');

    act(() =>
      handleFrame(
        { type: 'MESSAGE', chatId: 'chat-1', message: message({ id: 'm9', senderId: ben.userId, text: 'Still here!' }), clientMessageId: null },
        client,
      ),
    );

    expect((await screen.findByText('Still here!')).closest('li')).toHaveClass('theirs');
  });

  it('marks a message as not sent when the server refuses it, and can try again', async () => {
    const { client } = renderChat();
    await screen.findByText('Is it available?');
    await typeAndSend('hello?');
    const clientMessageId = socket.send.mock.calls[0][0].clientMessageId;

    act(() => handleFrame({ type: 'ERROR', code: 'CHAT_CLOSED', message: 'closed', clientMessageId }, client));
    expect(await screen.findByText(/Not sent\./)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));

    expect(socket.send).toHaveBeenCalledTimes(2);
    expect(socket.send.mock.calls[1][0]).toMatchObject({ text: 'hello?' });
    expect(screen.getAllByText('hello?')).toHaveLength(1);   // the failed copy is gone
  });

  it('sends over REST when the socket is down', async () => {
    socket.send.mockReturnValue(false);
    vi.mocked(chatsApi.sendMessageOverRest).mockResolvedValue(
      message({ id: 'm-rest', text: 'sent by rest', createdAt: '2026-01-01T10:08:00Z' }),
    );
    renderChat();
    await screen.findByText('Is it available?');

    await typeAndSend('sent by rest');

    expect(chatsApi.sendMessageOverRest).toHaveBeenCalledWith('chat-1', 'sent by rest');
    expect(await screen.findByText('sent by rest')).toBeInTheDocument();
    await vi.waitFor(() => expect(screen.getByText('sent by rest').closest('li')).toHaveClass('sent'));
  });

  it('marks the message as not sent when REST fails too', async () => {
    socket.send.mockReturnValue(false);
    vi.mocked(chatsApi.sendMessageOverRest).mockRejectedValue(new ApiError(503, 'SERVICE_UNAVAILABLE', 'down'));
    renderChat();
    await screen.findByText('Is it available?');

    await typeAndSend('anyone?');

    expect(await screen.findByText(/Not sent\./)).toBeInTheDocument();
  });

  it('loads older messages from where the oldest one is', async () => {
    const full = Array.from({ length: 30 }, (_, i) =>
      message({ id: `m${i}`, text: `message ${i}`, createdAt: `2026-01-01T10:${String(59 - i).padStart(2, '0')}:00Z` }),
    );
    vi.mocked(chatsApi.fetchMessages).mockResolvedValueOnce(full).mockResolvedValueOnce([message({ id: 'old', text: 'long ago' })]);
    renderChat();

    await userEvent.click(await screen.findByRole('button', { name: 'Load older messages' }));

    expect(chatsApi.fetchMessages).toHaveBeenLastCalledWith('chat-1', '2026-01-01T10:30:00Z', 30);
    expect(await screen.findByText('long ago')).toBeInTheDocument();
  });

  it('does not offer older messages when there are few', async () => {
    renderChat();
    await screen.findByText('Is it available?');

    expect(screen.queryByRole('button', { name: 'Load older messages' })).not.toBeInTheDocument();
  });

  it('does not send an empty message', async () => {
    renderChat();
    await screen.findByText('Is it available?');

    await userEvent.type(screen.getByLabelText('Message'), '   {Enter}');

    expect(socket.send).not.toHaveBeenCalled();
  });

  it('offers the usual questions to start with, and sends one with a tap', async () => {
    vi.mocked(chatsApi.fetchMessages).mockResolvedValue([]);
    renderChat();

    await userEvent.click(await screen.findByRole('button', { name: 'Is this still available?' }));

    expect(socket.send).toHaveBeenCalledWith(expect.objectContaining({ type: 'SEND', text: 'Is this still available?' }));
  });

  it('offers polite answers when the other person spoke last, and not when I did', async () => {
    renderChat();   // the history ends with a message from the other person
    expect(await screen.findByRole('button', { name: 'Sounds good 👍' })).toBeInTheDocument();
  });

  it('has no quick replies once I have spoken last, or when the chat is closed', async () => {
    vi.mocked(chatsApi.fetchMessages).mockResolvedValue([message({ id: 'm9', senderId: asha.userId, text: 'Hello' })]);
    const { unmount } = renderChat();
    await screen.findByText('Hello');
    expect(screen.queryByRole('group', { name: 'Quick replies' })).not.toBeInTheDocument();
    unmount();

    vi.mocked(chatsApi.fetchMessages).mockResolvedValue([]);
    vi.mocked(chatsApi.fetchChat).mockResolvedValue(chatView({ canSend: false }));
    renderChat();
    await screen.findByText(/You can still read this chat/);
    expect(screen.queryByRole('group', { name: 'Quick replies' })).not.toBeInTheDocument();
  });

  it('puts a day label above the first message of each day', async () => {
    renderChat();

    expect((await screen.findAllByRole('separator')).length).toBeGreaterThan(0);
  });

  it('marks the chat as read when it is opened', async () => {
    renderChat();

    await screen.findByText('Is it available?');

    await vi.waitFor(() => expect(chatsApi.markChatRead).toHaveBeenCalledWith('chat-1'));
  });
});
