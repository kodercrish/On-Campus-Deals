import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { asha, ben, chatView, listingCard, listingDetails } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import { AuthProvider } from '../auth/AuthProvider';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import * as authApi from '../auth/authApi';
import * as chatsApi from '../chat/chatsApi';
import * as listingsApi from '../listings/listingsApi';
import * as browseApi from './browseApi';
import { ListingDetailsPage } from './ListingDetailsPage';

vi.mock('../auth/authApi');
vi.mock('../chat/chatsApi');
vi.mock('../listings/listingsApi');
vi.mock('./browseApi');

function renderDetails(signedInAs = asha) {
  vi.mocked(authApi.fetchMe).mockResolvedValue(signedInAs);
  return renderWithProviders(
    <AuthProvider>
      <Routes>
        <Route element={<ProtectedRoute />}>
          <Route path="/listings/:id" element={<ListingDetailsPage />} />
          <Route path="/chats/:chatId" element={<p>chat page</p>} />
          <Route path="/my-listings" element={<p>my listings page</p>} />
        </Route>
      </Routes>
    </AuthProvider>,
    { route: '/listings/listing-1' },
  );
}

describe('ListingDetailsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(chatsApi.markChatRead).mockResolvedValue();
    vi.mocked(chatsApi.fetchUnreadCount).mockResolvedValue(0);
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    vi.mocked(browseApi.fetchListing).mockResolvedValue(listingDetails());
    vi.mocked(browseApi.fetchInsights).mockResolvedValue({ deal: null, similar: [] });
  });

  it('shows everything about the listing', async () => {
    vi.mocked(browseApi.fetchListing).mockResolvedValue(
      listingDetails({
        title: 'Physics book',
        price: 450,
        description: 'Second edition, no markings.',
        media: [{ id: 'p1', type: 'IMAGE', url: 'https://img/1', position: 0 }],
      }),
    );

    renderDetails();

    expect(await screen.findByRole('heading', { name: 'Physics book' })).toBeInTheDocument();
    expect(screen.getAllByLabelText('₹450').length).toBeGreaterThan(0);
    expect(screen.getByText('Second edition, no markings.')).toBeInTheDocument();
    expect(screen.getAllByText('Ben').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Books').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Used').length).toBeGreaterThan(0);
    expect(document.querySelector('img')).toHaveAttribute('src', 'https://img/1');
  });

  it('lets a buyer start a chat and goes to it', async () => {
    vi.mocked(chatsApi.openChat).mockResolvedValue(chatView({ id: 'chat-7' }));
    renderDetails();

    await userEvent.click(await screen.findByRole('button', { name: 'Chat with seller' }));

    expect(chatsApi.openChat).toHaveBeenCalledWith('listing-1');
    expect(await screen.findByText('chat page')).toBeInTheDocument();
  });

  it('shows why a chat could not be started', async () => {
    vi.mocked(chatsApi.openChat).mockRejectedValue(new ApiError(409, 'LISTING_UNAVAILABLE', 'gone'));
    renderDetails();

    await userEvent.click(await screen.findByRole('button', { name: 'Chat with seller' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('no longer available');
  });

  it('gives the owner the management buttons instead of the chat button', async () => {
    renderDetails(ben);

    expect(await screen.findByRole('link', { name: 'Edit' })).toHaveAttribute('href', '/listings/listing-1/edit');
    expect(screen.getByRole('button', { name: 'Mark as sold' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Chat with seller' })).not.toBeInTheDocument();
  });

  it('lets the owner mark it as sold', async () => {
    vi.mocked(listingsApi.markSold).mockResolvedValue({} as never);
    renderDetails(ben);

    await userEvent.click(await screen.findByRole('button', { name: 'Mark as sold' }));

    expect(listingsApi.markSold).toHaveBeenCalledWith('listing-1');
  });

  it('takes the owner to My listings after removing it', async () => {
    vi.mocked(listingsApi.removeListing).mockResolvedValue();
    renderDetails(ben);

    await userEvent.click(await screen.findByRole('button', { name: 'Remove' }));

    expect(await screen.findByText('my listings page')).toBeInTheDocument();
  });

  it('says a sold item is no longer available instead of offering a chat', async () => {
    vi.mocked(browseApi.fetchListing).mockResolvedValue(listingDetails({ status: 'SOLD' }));

    renderDetails();

    expect(await screen.findByText('This item is no longer available.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Chat with seller' })).not.toBeInTheDocument();
  });

  it('says so when the listing does not exist', async () => {
    vi.mocked(browseApi.fetchListing).mockRejectedValue(new ApiError(404, 'LISTING_NOT_FOUND', 'Listing not found'));

    renderDetails();

    expect(await screen.findByRole('alert')).toHaveTextContent('This listing is no longer available.');
  });

  it('shows the price check and other listings like this one', async () => {
    vi.mocked(browseApi.fetchListing).mockResolvedValue(listingDetails({ price: 450 }));
    vi.mocked(browseApi.fetchInsights).mockResolvedValue({
      deal: { rating: 'GREAT', fairPrice: 600 },
      similar: [listingCard({ id: 'other', title: 'Chemistry book', ownerName: 'Carol' })],
    });

    renderDetails();

    expect(await screen.findByRole('region', { name: 'Price check' })).toHaveTextContent('25% below');
    const similar = await screen.findByRole('region', { name: 'You might also like' });
    expect(within(similar).getByRole('link', { name: /Chemistry book/ })).toHaveAttribute('href', '/listings/other');
  });

  it('opens fine when the advice service is down', async () => {
    vi.mocked(browseApi.fetchInsights).mockRejectedValue(new ApiError(503, 'SERVICE_UNAVAILABLE', 'down'));

    renderDetails();

    expect(await screen.findByRole('heading', { name: 'Physics book' })).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Price check' })).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('does not rate the price of something already sold', async () => {
    vi.mocked(browseApi.fetchListing).mockResolvedValue(listingDetails({ status: 'SOLD' }));
    vi.mocked(browseApi.fetchInsights).mockResolvedValue({ deal: { rating: 'FAIR', fairPrice: 450 }, similar: [] });

    renderDetails();

    expect(await screen.findByText('This item is no longer available.')).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Price check' })).not.toBeInTheDocument();
  });
});
