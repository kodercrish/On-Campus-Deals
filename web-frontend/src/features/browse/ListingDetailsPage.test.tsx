import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { asha, ben, chatView, listingDetails } from '../../test/fixtures';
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
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    vi.mocked(browseApi.fetchListing).mockResolvedValue(listingDetails());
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
    expect(screen.getByText('₹450.00')).toBeInTheDocument();
    expect(screen.getByText('Second edition, no markings.')).toBeInTheDocument();
    expect(screen.getByText(/Sold by Ben/)).toBeInTheDocument();
    expect(screen.getByText('Books · Used')).toBeInTheDocument();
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
});
