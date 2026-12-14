import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Spinner } from '../../shared/components/Spinner';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { categoryLabel, conditionLabel } from '../../shared/constants';
import { formatDate, formatPrice } from '../../shared/format';
import { useCurrentUser } from '../auth/AuthProvider';
import { openChat } from '../chat/chatsApi';
import { ListingActions } from '../listings/ListingActions';
import { useListingMutations } from '../listings/useListingMutations';
import { MediaGallery } from '../media/MediaGallery';
import { useListing } from './hooks';

/** One listing in full. The owner gets the management buttons; everybody else gets "Chat with seller". */
export function ListingDetailsPage() {
  const { id = '' } = useParams();
  const me = useCurrentUser();
  const navigate = useNavigate();
  const listing = useListing(id);
  const { sold, relist, remove } = useListingMutations();
  const [actionError, setActionError] = useState<unknown>(null);

  const startChat = useMutation({
    mutationFn: () => openChat(id),
    onSuccess: (chat) => navigate(`/chats/${chat.id}`),
  });

  async function run(action: () => Promise<unknown>, then?: () => void) {
    setActionError(null);
    try {
      await action();
      then?.();
    } catch (failure) {
      setActionError(failure);
    }
  }

  if (listing.isPending) return <Spinner />;
  if (listing.isError) return <ErrorMessage error={listing.error} onRetry={() => void listing.refetch()} />;

  const details = listing.data;
  const isOwner = details.owner.userId === me.userId;
  const busy = sold.isPending || relist.isPending || remove.isPending;

  return (
    <article className="details">
      <div className="details-media">
        <MediaGallery media={details.media} />
      </div>

      <div className="details-info">
        <h1>{details.title}</h1>
        <p className="price price-large">{formatPrice(details.price)}</p>
        <p>
          <StatusBadge status={details.status} />{' '}
          <span className="muted">
            {categoryLabel(details.category)} · {conditionLabel(details.condition)}
          </span>
        </p>
        <p className="description">{details.description}</p>
        <p className="muted small">
          Sold by {details.owner.name} · posted {formatDate(details.createdAt)}
        </p>

        {actionError != null && <ErrorMessage error={actionError} />}

        {isOwner ? (
          <ListingActions
            listingId={details.id}
            status={details.status}
            busy={busy}
            onSold={() => void run(() => sold.mutateAsync(details.id))}
            onRelist={() => void run(() => relist.mutateAsync(details.id))}
            onRemove={() => void run(() => remove.mutateAsync(details.id), () => navigate('/my-listings'))}
          />
        ) : details.status === 'ACTIVE' ? (
          <>
            {startChat.isError && <ErrorMessage error={startChat.error} />}
            <Button variant="primary" disabled={startChat.isPending} onClick={() => startChat.mutate()}>
              Chat with seller
            </Button>
          </>
        ) : (
          <p className="notice">This item is no longer available.</p>
        )}
      </div>
    </article>
  );
}
