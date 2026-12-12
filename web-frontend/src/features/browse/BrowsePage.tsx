import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Pagination } from '../../shared/components/Pagination';
import { Spinner } from '../../shared/components/Spinner';
import { FilterPanel } from './FilterPanel';
import { ListingGrid } from './ListingGrid';
import { SearchBar } from './SearchBar';
import { useListingSearch } from './hooks';
import { useSearchCriteria } from './useSearchCriteria';

/** The home page: search and browse what other students are selling. */
export function BrowsePage() {
  const [criteria, update] = useSearchCriteria();
  const search = useListingSearch(criteria);

  return (
    <div className="browse">
      <SearchBar value={criteria.q} onSearch={(q) => update({ q })} />
      <FilterPanel criteria={criteria} onChange={update} />

      {search.isPending && <Spinner />}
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
    </div>
  );
}
