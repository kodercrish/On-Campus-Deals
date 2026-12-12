import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { listingCard } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import { BrowsePage } from './BrowsePage';
import * as browseApi from './browseApi';

vi.mock('./browseApi', async (importOriginal) => ({
  ...(await importOriginal<typeof import('./browseApi')>()),
  searchListings: vi.fn(),
}));

/** Shows the address, so a test can see what the page put in it. */
function Address() {
  return <output data-testid="address">{useLocation().search}</output>;
}

function renderBrowse(route = '/') {
  return renderWithProviders(
    <>
      <BrowsePage />
      <Address />
    </>,
    { route },
  );
}

const page = (items = [listingCard()], overrides = {}) => ({
  items,
  page: 0,
  size: 20,
  totalItems: items.length,
  totalPages: 1,
  ...overrides,
});

describe('BrowsePage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(browseApi.searchListings).mockResolvedValue(page());
  });

  it('shows what other students are selling', async () => {
    vi.mocked(browseApi.searchListings).mockResolvedValue(
      page([
        listingCard({ id: 'a', title: 'Physics book', price: 450, ownerName: 'Ben' }),
        listingCard({ id: 'b', title: 'Desk lamp', price: 1250.5, ownerName: 'Asha' }),
      ]),
    );

    renderBrowse();

    const physics = await screen.findByRole('link', { name: /Physics book/ });
    expect(physics).toHaveAttribute('href', '/listings/a');
    expect(within(physics).getByText('₹450.00')).toBeInTheDocument();
    expect(within(physics).getByText('Sold by Ben')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Desk lamp/ })).toHaveTextContent('₹1,250.50');
  });

  it('shows a message when nothing matches', async () => {
    vi.mocked(browseApi.searchListings).mockResolvedValue(page([]));

    renderBrowse();

    expect(await screen.findByText('Nothing found')).toBeInTheDocument();
  });

  it('searches with what is in the address', async () => {
    renderBrowse('/?q=lamp&category=ELECTRONICS&page=0');

    await screen.findByRole('link', { name: /Physics book/ });

    expect(browseApi.searchListings).toHaveBeenCalledWith(
      expect.objectContaining({ q: 'lamp', category: 'ELECTRONICS', page: 0 }),
    );
    expect(screen.getByLabelText('Search listings')).toHaveValue('lamp');
    expect(screen.getByLabelText('Category')).toHaveValue('ELECTRONICS');
  });

  it('puts a new search into the address and searches again', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.type(screen.getByLabelText('Search listings'), 'cycle{Enter}');

    expect(screen.getByTestId('address')).toHaveTextContent('?q=cycle');
    expect(browseApi.searchListings).toHaveBeenLastCalledWith(expect.objectContaining({ q: 'cycle' }));
  });

  it('filters by category straight away', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.selectOptions(screen.getByLabelText('Category'), 'CYCLES');

    expect(screen.getByTestId('address')).toHaveTextContent('?category=CYCLES');
  });

  it('applies the price range when asked', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.type(screen.getByLabelText('Minimum price'), '100');
    await userEvent.type(screen.getByLabelText('Maximum price'), '500');
    expect(screen.getByTestId('address')).toHaveTextContent(/^$/);   // nothing yet
    await userEvent.click(screen.getByRole('button', { name: 'Apply' }));

    expect(screen.getByTestId('address')).toHaveTextContent('minPrice=100&maxPrice=500');
  });

  it('goes to the next page', async () => {
    vi.mocked(browseApi.searchListings).mockResolvedValue(page([listingCard()], { totalPages: 3 }));
    renderBrowse('/?q=book');
    await screen.findByText('Page 1 of 3');

    await userEvent.click(screen.getByRole('button', { name: 'Next' }));

    expect(screen.getByTestId('address')).toHaveTextContent('?q=book&page=1');
  });

  it('offers a retry when the search fails', async () => {
    vi.mocked(browseApi.searchListings).mockRejectedValueOnce(new Error('offline'));
    vi.mocked(browseApi.searchListings).mockResolvedValueOnce(page());

    renderBrowse();
    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }));

    expect(await screen.findByRole('link', { name: /Physics book/ })).toBeInTheDocument();
  });
});
