import { Link } from 'react-router-dom';
import { Button } from '../../shared/components/Button';
import type { ListingStatus } from '../../shared/types';
import { allowedActions } from './allowedActions';

interface ListingActionsProps {
  listingId: string;
  status: ListingStatus;
  busy?: boolean;
  onSold: () => void;
  onRelist: () => void;
  onRemove: () => void;
}

/** The owner's buttons for a listing. Which ones show depends on its status. */
export function ListingActions({ listingId, status, busy, onSold, onRelist, onRemove }: ListingActionsProps) {
  const actions = allowedActions(status);

  function confirmRemove() {
    if (window.confirm('Remove this listing? This cannot be undone.')) {
      onRemove();
    }
  }

  return (
    <div className="listing-actions">
      {actions.includes('edit') && (
        <Link className="btn btn-secondary" to={`/listings/${listingId}/edit`}>
          Edit
        </Link>
      )}
      {actions.includes('sold') && (
        <Button disabled={busy} onClick={onSold}>
          Mark as sold
        </Button>
      )}
      {actions.includes('relist') && (
        <Button disabled={busy} onClick={onRelist}>
          Relist
        </Button>
      )}
      {actions.includes('remove') && (
        <Button variant="danger" disabled={busy} onClick={confirmRemove}>
          Remove
        </Button>
      )}
    </div>
  );
}
