import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { chatView } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import * as chatsApi from './chatsApi';
import { MyChatsPage } from './MyChatsPage';

vi.mock('./chatsApi');

const page = (items = [chatView()], overrides = {}) => ({
  items,
  page: 0,
  size: 20,
  totalItems: items.length,
  totalPages: 1,
  ...overrides,
});

describe('MyChatsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(chatsApi.markChatRead).mockResolvedValue();
    vi.mocked(chatsApi.fetchUnreadCount).mockResolvedValue(0);
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(page());
  });

  it('lists the conversations with the other person and the last message', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(
      page([
        chatView({ id: 'chat-1', lastMessagePreview: 'Is it available?' }),
        chatView({
          id: 'chat-2',
          listing: { id: 'listing-2', title: 'Desk lamp', thumbnailUrl: null, status: 'ACTIVE' },
          otherUser: { userId: 'u2', name: 'Asha' },
          lastMessagePreview: 'Can you do 200?',
        }),
      ]),
    );

    renderWithProviders(<MyChatsPage />);

    const first = await screen.findByRole('link', { name: /Physics book/ });
    expect(first).toHaveAttribute('href', '/chats/chat-1');
    expect(within(first).getByText('Ben')).toBeInTheDocument();
    expect(within(first).getByText('Is it available?')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Desk lamp/ })).toHaveAttribute('href', '/chats/chat-2');
  });

  it('marks chats whose listing is gone as closed', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(page([chatView({ canSend: false })]));

    renderWithProviders(<MyChatsPage />);

    expect(await screen.findByText('Closed')).toBeInTheDocument();
  });

  it('says so when there are no chats yet', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(page([]));

    renderWithProviders(<MyChatsPage />);

    expect(await screen.findByText('No chats yet')).toBeInTheDocument();
  });

  it('shows a chat without messages as such', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(page([chatView({ lastMessagePreview: null, lastMessageAt: null })]));

    renderWithProviders(<MyChatsPage />);

    expect(await screen.findByText('No messages yet')).toBeInTheDocument();
  });

  it('moves between pages', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(page([chatView()], { totalPages: 2 }));
    renderWithProviders(<MyChatsPage />);

    await userEvent.click(await screen.findByRole('button', { name: 'Next' }));

    expect(chatsApi.fetchChats).toHaveBeenLastCalledWith(1);
  });

  it('shows how many messages are unread and makes those chats stand out', async () => {
    vi.mocked(chatsApi.fetchChats).mockResolvedValue(
      page([chatView({ id: 'chat-1', unreadCount: 3 }), chatView({ id: 'chat-2', unreadCount: 0 })]),
    );

    renderWithProviders(<MyChatsPage />, { route: '/chats' });

    expect(await screen.findByLabelText('3 unread')).toHaveTextContent('3');
    const links = screen.getAllByRole('link');
    expect(links[0]).toHaveClass('unread');
    expect(links[1]).not.toHaveClass('unread');
  });
});
