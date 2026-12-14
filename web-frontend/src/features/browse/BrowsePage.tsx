import { Link } from 'react-router-dom';
import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { ListingSkeletons } from '../../shared/components/ListingSkeletons';
import { Pagination } from '../../shared/components/Pagination';
import { CATEGORIES, CATEGORY_EMOJI, SORTS, categoryLabel, conditionLabel } from '../../shared/constants';
import type { SearchCriteria, SortKey } from '../../shared/types';
import { DealsRow } from './DealsRow';
import { FilterPanel } from './FilterPanel';
import { ListingGrid } from './ListingGrid';
import { useListingSearch } from './hooks';
import { useSearchCriteria } from './useSearchCriteria';

/** True when nothing is searched or filtered: the page shows the front-page extras. */
function isUntouched(criteria: SearchCriteria): boolean {
  return !criteria.q && !criteria.category && !criteria.condition && !criteria.minPrice && !criteria.maxPrice
    && criteria.sort === 'newest' && criteria.page === 0;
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

  return (
    <div className="browse">
      {home && (
        <>
          <section className="hero">
            <div>
              <h1>
                Campus deals, from people <em>you actually know.</em>
              </h1>
              <p>Buy and sell books, cycles, laptops and hostel essentials with students on your campus. No shipping, no fees.</p>
              <div className="hero-actions">
                <Link to="/sell" className="btn btn-primary btn-large">
                  <Icon name="plus" size={18} />
                  Sell something
                </Link>
                <Link to="/?sort=price_asc" className="btn btn-large">
                  Cheapest first
                </Link>
              </div>
            </div>
            <div className="hero-stats" aria-label="At a glance">
              <div>
                <strong>{search.data?.totalItems ?? '–'}</strong>
                <span>items for sale</span>
              </div>
              <div>
                <strong>₹0</strong>
                <span>fees, ever</span>
              </div>
              <div>
                <strong>1</strong>
                <span>campus</span>
              </div>
              <div>
                <strong>Live</strong>
                <span>chat with sellers</span>
              </div>
            </div>
          </section>

          <section className="section" aria-labelledby="shop-title">
            <div className="section-head">
              <h2 id="shop-title">Shop by category</h2>
            </div>
            <div className="tiles">
              {CATEGORIES.map((c) => (
                <Link key={c.value} to={`/?category=${c.value}`} className="tile">
                  <span className="tile-icon" aria-hidden="true">
                    {CATEGORY_EMOJI[c.value]}
                  </span>
                  {c.label}
                </Link>
              ))}
            </div>
          </section>

          <DealsRow />
        </>
      )}

      <div className="results">
        <FilterPanel criteria={criteria} onChange={update} />

        <section aria-label="Listings">
          <div className="results-head">
            <h1>{home ? 'Fresh on campus' : search.data ? `${search.data.totalItems} ${search.data.totalItems === 1 ? 'result' : 'results'}` : 'Results'}</h1>
            <label className="field">
              <span>Sort by</span>
              <select value={criteria.sort} onChange={(e) => update({ sort: e.target.value as SortKey })}>
                {SORTS.map((s) => (
                  <option key={s.value} value={s.value}>
                    {s.label}
                  </option>
                ))}
              </select>
            </label>
          </div>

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
            </>
          )}
        </section>
      </div>
    </div>
  );
}
