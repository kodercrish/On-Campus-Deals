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
  fetchDeals: vi.fn(),
  fetchCategoryPreview: vi.fn(),
  fetchRelated: vi.fn(),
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
    vi.mocked(browseApi.fetchDeals).mockResolvedValue([]);
    vi.mocked(browseApi.fetchCategoryPreview).mockResolvedValue(page([]));
    vi.mocked(browseApi.fetchRelated).mockResolvedValue([]);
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
    expect(within(physics).getByLabelText('₹450')).toBeInTheDocument();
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
    expect(screen.getByRole('button', { name: 'Electronics' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('filters by category straight away', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.click(screen.getByRole('button', { name: 'Cycles' }));

    expect(screen.getByTestId('address')).toHaveTextContent('?category=CYCLES');
  });

  it('applies the price range when asked', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.type(screen.getByLabelText('Minimum price'), '100');
    await userEvent.type(screen.getByLabelText('Maximum price'), '500');
    expect(screen.getByTestId('address')).toHaveTextContent(/^$/);   // nothing yet
    await userEvent.click(screen.getByRole('button', { name: 'Go' }));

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

  it('shows the great deals row on the front page, and only there', async () => {
    vi.mocked(browseApi.fetchDeals).mockResolvedValue([
      listingCard({ id: 'deal', title: 'Cheap cycle', price: 3000, deal: { rating: 'GREAT', fairPrice: 4000 } }),
    ]);

    renderBrowse();

    const row = await screen.findByRole('region', { name: 'Great deals right now' });
    expect(within(row).getByRole('link', { name: /Cheap cycle/ })).toHaveTextContent('-25%Great deal');
  });

  it('leaves the front page extras out once something is searched', async () => {
    vi.mocked(browseApi.fetchDeals).mockResolvedValue([listingCard({ id: 'deal', title: 'Cheap cycle' })]);

    renderBrowse('/?q=lamp');
    await screen.findByRole('link', { name: /Physics book/ });

    expect(screen.queryByRole('region', { name: 'Great deals right now' })).not.toBeInTheDocument();
    expect(screen.queryByText('Shop by category')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Remove filter “lamp”' })).toBeInTheDocument();
  });

  it('removes a filter with its chip', async () => {
    renderBrowse('/?category=BOOKS&condition=USED');
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.click(screen.getByRole('button', { name: 'Remove filter Books' }));

    expect(screen.getByTestId('address')).toHaveTextContent('?condition=USED');
  });

  it('carries on without a deals row when that request fails', async () => {
    vi.mocked(browseApi.fetchDeals).mockRejectedValue(new Error('down'));

    renderBrowse();

    expect(await screen.findByRole('link', { name: /Physics book/ })).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Great deals right now' })).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows a card per category on the front page, with its newest listings', async () => {
    vi.mocked(browseApi.fetchCategoryPreview).mockImplementation(async (category) =>
      category === 'CYCLES' ? page([listingCard({ id: 'c1', title: 'Hero Sprint cycle' })]) : page([]),
    );

    renderBrowse();

    const card = await screen.findByRole('region', { name: 'Cycles' });
    expect(await within(card).findByRole('link', { name: /Hero Sprint cycle/ })).toHaveAttribute('href', '/listings/c1');
    expect(within(card).getByRole('link', { name: 'See more' })).toHaveAttribute('href', '/?category=CYCLES');
    expect(screen.queryByRole('region', { name: 'Books' })).not.toBeInTheDocument();   // empty categories are left out
  });

  it('filters by a price range with one click', async () => {
    renderBrowse();
    await screen.findByRole('link', { name: /Physics book/ });

    await userEvent.click(screen.getByRole('button', { name: 'Under ₹500' }));

    expect(screen.getByTestId('address')).toHaveTextContent('?maxPrice=500');
  });

  it('says how many results a search found', async () => {
    vi.mocked(browseApi.searchListings).mockResolvedValue(page([listingCard()], { totalItems: 31, totalPages: 2 }));

    renderBrowse('/?q=book');

    expect(await screen.findByText(/1-1 of 31 results for/)).toHaveTextContent('1-1 of 31 results for “book”');
  });

  it('shows related listings under a search, without repeating the results', async () => {
    vi.mocked(browseApi.searchListings).mockResolvedValue(page([listingCard({ id: 'hero', title: 'Hero Sprint cycle' })]));
    vi.mocked(browseApi.fetchRelated).mockResolvedValue([
      listingCard({ id: 'hero', title: 'Hero Sprint cycle' }),
      listingCard({ id: 'lock', title: 'Cycle lock' }),
    ]);

    renderBrowse('/?q=hero%20cycle');

    const row = await screen.findByRole('region', { name: 'Related to your search' });
    expect(browseApi.fetchRelated).toHaveBeenCalledWith('hero cycle', '');
    expect(within(row).getByRole('link', { name: /Cycle lock/ })).toBeInTheDocument();
    expect(within(row).queryByRole('link', { name: /Hero Sprint cycle/ })).not.toBeInTheDocument();
  });

  it('has no related row without a search', async () => {
    renderBrowse('/?category=BOOKS');
    await screen.findByRole('link', { name: /Physics book/ });

    expect(browseApi.fetchRelated).not.toHaveBeenCalled();
    expect(screen.queryByRole('region', { name: 'Related to your search' })).not.toBeInTheDocument();
  });
});
