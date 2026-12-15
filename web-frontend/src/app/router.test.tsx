import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { asha } from '../test/fixtures';
import { renderWithProviders } from '../test/render';
import { AuthProvider } from '../features/auth/AuthProvider';
import * as authApi from '../features/auth/authApi';
import * as browseApi from '../features/browse/browseApi';
import * as chatsApi from '../features/chat/chatsApi';
import { AppRoutes } from './router';

vi.mock('../features/auth/authApi');
vi.mock('../features/browse/browseApi');
vi.mock('../features/chat/chatsApi');

// The shell opens a live socket; in these tests there is no server to connect to.
vi.stubGlobal(
  'WebSocket',
  class {
    onopen?: () => void;
    close() {}
    send() {}
  },
);

function renderApp(route: string) {
  return renderWithProviders(
    <AuthProvider>
      <AppRoutes />
    </AuthProvider>,
    { route },
  );
}

describe('AppRoutes', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(chatsApi.markChatRead).mockResolvedValue();
    vi.mocked(chatsApi.fetchUnreadCount).mockResolvedValue(0);
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);
    vi.mocked(authApi.fetchProviderInfo).mockResolvedValue({ provider: 'microsoft', buttonLabel: 'Sign in with Microsoft' });
    vi.mocked(browseApi.searchListings).mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 });
    vi.mocked(chatsApi.fetchChats).mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 });
    vi.mocked(browseApi.fetchDeals).mockResolvedValue([]);
    vi.mocked(browseApi.fetchCategoryPreview).mockResolvedValue({ items: [], page: 0, size: 4, totalItems: 0, totalPages: 0 });
  });

  it('sends a visitor who is not signed in to the login page', async () => {
    vi.mocked(authApi.fetchMe).mockResolvedValue(null);

    renderApp('/chats');

    expect(await screen.findByRole('link', { name: 'Sign in with Microsoft' })).toBeInTheDocument();
  });

  it('shows the listings to a signed-in user, inside the shell with the navigation', async () => {
    renderApp('/');

    expect(await screen.findByText('Nothing found')).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: 'Main' });
    expect(nav).toHaveTextContent('My listings');
    expect(nav).toHaveTextContent('My chats');
    expect(screen.getByText('Hello, Asha')).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: 'Categories' })).toHaveTextContent('Cycles');
    expect(screen.getByText(/version dev/)).toBeInTheDocument();
  });

  it('moves between pages with the navigation', async () => {
    renderApp('/');
    await screen.findByText('Nothing found');

    await userEvent.click(screen.getByRole('link', { name: /My chats/ }));

    expect(await screen.findByText('No chats yet')).toBeInTheDocument();
  });

  it('shows the sell form', async () => {
    renderApp('/sell');

    expect(await screen.findByRole('heading', { name: 'Sell something' })).toBeInTheDocument();
  });

  it('has a page for addresses that do not exist', async () => {
    renderApp('/no/such/page');

    expect(await screen.findByText('Page not found')).toBeInTheDocument();
  });

  it('signs the user out and goes back to the login page', async () => {
    vi.mocked(authApi.logout).mockResolvedValue();
    renderApp('/');
    await screen.findByText('Nothing found');

    await userEvent.click(screen.getByRole('button', { name: 'Sign out' }));

    expect(authApi.logout).toHaveBeenCalled();
    expect(await screen.findByRole('link', { name: 'Sign in with Microsoft' })).toBeInTheDocument();
  });
});
