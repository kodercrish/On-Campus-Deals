import { useState } from 'react';
import { Link } from 'react-router-dom';
import { EmptyState } from '../../shared/components/EmptyState';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Spinner } from '../../shared/components/Spinner';
import { ListingGrid } from '../browse/ListingGrid';
import { useMyListings } from '../browse/hooks';
import { ListingActions } from './ListingActions';
import { useListingMutations } from './useListingMutations';

/** The signed-in user's own active and sold listings, with the buttons to manage them. */
export function MyListingsPage() {
  const mine = useMyListings();
  const { sold, relist, remove } = useListingMutations();
  const [actionError, setActionError] = useState<unknown>(null);
  const busy = sold.isPending || relist.isPending || remove.isPending;

  async function run(action: () => Promise<unknown>) {
    setActionError(null);
    try {
      await action();
    } catch (failure) {
      setActionError(failure);
    }
  }

  if (mine.isPending) return <Spinner />;
  if (mine.isError) return <ErrorMessage error={mine.error} onRetry={() => void mine.refetch()} />;

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>My listings</h1>
          <p>Everything you have for sale or have already sold.</p>
        </div>
        <Link to="/sell" className="btn btn-primary">
          Sell something
        </Link>
      </div>
      {actionError != null && <ErrorMessage error={actionError} />}
      {mine.data.length === 0 ? (
        <EmptyState title="You have nothing for sale">
          <Link to="/sell">Post your first listing</Link>
        </EmptyState>
      ) : (
        <ListingGrid
          listings={mine.data}
          renderActions={(listing) => (
            <ListingActions
              listingId={listing.id}
              status={listing.status}
              busy={busy}
              onSold={() => void run(() => sold.mutateAsync(listing.id))}
              onRelist={() => void run(() => relist.mutateAsync(listing.id))}
              onRemove={() => void run(() => remove.mutateAsync(listing.id))}
            />
          )}
        />
      )}
    </div>
  );
}
