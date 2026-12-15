import { Link } from 'react-router-dom';
import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { ListingSkeletons } from '../../shared/components/ListingSkeletons';
import { Pagination } from '../../shared/components/Pagination';
import { SORTS, categoryLabel, conditionLabel } from '../../shared/constants';
import type { Page, ListingCard, SearchCriteria, SortKey } from '../../shared/types';
import { DealsRow } from './DealsRow';
import { FilterPanel } from './FilterPanel';
import { HomeCards } from './HomeCards';
import { ListingGrid } from './ListingGrid';
import { RelatedRow } from './RelatedRow';
import { useListingSearch } from './hooks';
import { useSearchCriteria } from './useSearchCriteria';

/** True when nothing is searched or filtered: the page shows the front-page extras. */
function isUntouched(criteria: SearchCriteria): boolean {
  return !criteria.q && !criteria.category && !criteria.condition && !criteria.minPrice && !criteria.maxPrice
    && criteria.sort === 'newest' && criteria.page === 0;
}

/** "1-20 of 118 results for “lamp”" */
function resultsLine(page: Page<ListingCard>, q: string): string {
  if (page.totalItems === 0) return 'No results';
  const first = page.page * page.size + 1;
  const last = first + page.items.length - 1;
  return `${first}-${last} of ${page.totalItems} ${page.totalItems === 1 ? 'result' : 'results'}${q ? ' for' : ''}`;
}

/** The home page: search and browse what other students are selling. */
export function BrowsePage() {
  const [criteria, update] = useSearchCriteria();
  const search = useListingSearch(criteria);
  const home = isUntouched(criteria);

  const chips: { label: string; clear: Partial<SearchCriteria> }[] = [];
  if (criteria.q) chips.push({ label: `“${criteria.q}”`, clear: { q: '' } });
  if (criteria.category) chips.push({ label: categoryLabel(criteria.category), clear: { category: '' } });
  if (criteria.condition) chips.push({ label: conditionLabel(criteria.condition), clear: { condition: '' } });
  if (criteria.minPrice || criteria.maxPrice) {
    chips.push({ label: `₹${criteria.minPrice || '0'} to ${criteria.maxPrice ? `₹${criteria.maxPrice}` : 'any'}`, clear: { minPrice: '', maxPrice: '' } });
  }

  const sortControl = (
    <label className="field">
      <span>Sort by:&nbsp;</span>
      <select value={criteria.sort} onChange={(e) => update({ sort: e.target.value as SortKey })}>
        {SORTS.map((s) => (
          <option key={s.value} value={s.value}>
            {s.label}
          </option>
        ))}
      </select>
    </label>
  );

  return (
    <div className={home ? 'home' : 'browse'}>
      {home ? (
        <>
          <section className="hero">
            <h1>Everything you need for campus life, from people on your campus.</h1>
            <p>Books, cycles, laptops and hostel essentials. No shipping and no fees: meet, check it, pay.</p>
            <div className="hero-actions">
              <Link to="/sell" className="btn btn-primary btn-large">
                <Icon name="plus" size={18} />
                Sell something
              </Link>
              <Link to="/?sort=price_asc" className="btn btn-large">
                Cheapest first
              </Link>
            </div>
          </section>
          <HomeCards />
          <DealsRow />
        </>
      ) : (
        <div className="results-bar">
          <h1>
            {search.data ? resultsLine(search.data, criteria.q) : 'Searching…'}
            {criteria.q && search.data && search.data.totalItems > 0 && <strong> “{criteria.q}”</strong>}
          </h1>
          {sortControl}
        </div>
      )}

      <div className="results">
        <FilterPanel criteria={criteria} onChange={update} />

        <section className="results-main" aria-label="Listings">
          {home ? (
            <div className="shelf-head">
              <h2>Fresh on campus</h2>
              {sortControl}
            </div>
          ) : (
            <>
              <h2>Results</h2>
              <p className="muted">Check each listing's photos and description before you meet the seller.</p>
            </>
          )}

          {chips.length > 0 && (
            <div className="active-filters">
              {chips.map((chip) => (
                <button key={chip.label} type="button" className="chip-remove" aria-label={`Remove filter ${chip.label}`} onClick={() => update(chip.clear)}>
                  {chip.label}
                  <Icon name="close" size={13} />
                </button>
              ))}
            </div>
          )}

          {search.isPending && <ListingSkeletons />}
          {search.isError && <ErrorMessage error={search.error} onRetry={() => void search.refetch()} />}
          {search.data && (
            <>
              {search.data.items.length === 0 ? (
                <EmptyState title="Nothing found">Try a different search, or clear the filters.</EmptyState>
              ) : (
                <ListingGrid listings={search.data.items} />
              )}
              <Pagination page={search.data.page} totalPages={search.data.totalPages} onChange={(page) => update({ page })} />
              {criteria.q && (
                <RelatedRow q={criteria.q} category={criteria.category} shownIds={search.data.items.map((item) => item.id)} />
              )}
            </>
          )}
        </section>
      </div>
    </div>
  );
}
