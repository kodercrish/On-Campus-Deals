import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { listingCard } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import * as browseApi from '../browse/browseApi';
import * as listingsApi from './listingsApi';
import { MyListingsPage } from './MyListingsPage';

vi.mock('../browse/browseApi');
vi.mock('./listingsApi');

const active = listingCard({ id: 'a', title: 'Hero cycle', status: 'ACTIVE' });
const sold = listingCard({ id: 's', title: 'Old lamp', status: 'SOLD' });

function card(title: string) {
  return screen.getByRole('link', { name: new RegExp(title) }).closest('li') as HTMLElement;
}

describe('MyListingsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(browseApi.fetchMyListings).mockResolvedValue([active, sold]);
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('shows the buttons that fit each listing', async () => {
    renderWithProviders(<MyListingsPage />);
    await screen.findByRole('link', { name: /Hero cycle/ });

    const activeCard = within(card('Hero cycle'));
    expect(activeCard.getByRole('link', { name: 'Edit' })).toHaveAttribute('href', '/listings/a/edit');
    expect(activeCard.getByRole('button', { name: 'Mark as sold' })).toBeInTheDocument();
    expect(activeCard.queryByRole('button', { name: 'Relist' })).not.toBeInTheDocument();

    const soldCard = within(card('Old lamp'));
    expect(soldCard.getByRole('button', { name: 'Relist' })).toBeInTheDocument();
    expect(soldCard.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument();
    expect(soldCard.queryByRole('button', { name: 'Mark as sold' })).not.toBeInTheDocument();
  });

  it('marks a listing as sold', async () => {
    vi.mocked(listingsApi.markSold).mockResolvedValue({} as never);
    renderWithProviders(<MyListingsPage />);
    await screen.findByRole('link', { name: /Hero cycle/ });

    await userEvent.click(within(card('Hero cycle')).getByRole('button', { name: 'Mark as sold' }));

    expect(listingsApi.markSold).toHaveBeenCalledWith('a');
  });

  it('relists a sold listing', async () => {
    vi.mocked(listingsApi.relist).mockResolvedValue({} as never);
    renderWithProviders(<MyListingsPage />);
    await screen.findByRole('link', { name: /Old lamp/ });

    await userEvent.click(within(card('Old lamp')).getByRole('button', { name: 'Relist' }));

    expect(listingsApi.relist).toHaveBeenCalledWith('s');
  });

  it('removes a listing only after the seller confirms', async () => {
    vi.mocked(listingsApi.removeListing).mockResolvedValue();
    renderWithProviders(<MyListingsPage />);
    await screen.findByRole('link', { name: /Hero cycle/ });

    vi.mocked(window.confirm).mockReturnValueOnce(false);
    await userEvent.click(within(card('Hero cycle')).getByRole('button', { name: 'Remove' }));
    expect(listingsApi.removeListing).not.toHaveBeenCalled();

    await userEvent.click(within(card('Hero cycle')).getByRole('button', { name: 'Remove' }));
    expect(listingsApi.removeListing).toHaveBeenCalledWith('a');
  });

  it('shows the reason when the server refuses', async () => {
    vi.mocked(listingsApi.markSold).mockRejectedValue(
      new ApiError(409, 'INVALID_STATUS_CHANGE', 'A SOLD listing cannot become SOLD'),
    );
    renderWithProviders(<MyListingsPage />);
    await screen.findByRole('link', { name: /Hero cycle/ });

    await userEvent.click(within(card('Hero cycle')).getByRole('button', { name: 'Mark as sold' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('A SOLD listing cannot become SOLD');
  });

  it('invites the seller to post something when there is nothing yet', async () => {
    vi.mocked(browseApi.fetchMyListings).mockResolvedValue([]);

    renderWithProviders(<MyListingsPage />);

    expect(await screen.findByRole('link', { name: 'Post your first listing' })).toHaveAttribute('href', '/sell');
  });
});
