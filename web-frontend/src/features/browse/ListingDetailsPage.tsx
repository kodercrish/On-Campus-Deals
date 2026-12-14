import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { Spinner } from '../../shared/components/Spinner';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { categoryLabel, conditionLabel } from '../../shared/constants';
import { formatDate, formatPrice } from '../../shared/format';
import { useCurrentUser } from '../auth/AuthProvider';
import { openChat } from '../chat/chatsApi';
import { ListingActions } from '../listings/ListingActions';
import { useListingMutations } from '../listings/useListingMutations';
import { MediaGallery } from '../media/MediaGallery';
import { DealMeter } from './DealMeter';
import { ListingGrid } from './ListingGrid';
import { useInsights, useListing } from './hooks';

/** One listing in full. The owner gets the management buttons; everybody else gets "Chat with seller". */
export function ListingDetailsPage() {
  const { id = '' } = useParams();
  const me = useCurrentUser();
  const navigate = useNavigate();
  const listing = useListing(id);
  const insights = useInsights(id);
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
  const deal = insights.data?.deal;
  const similar = insights.data?.similar ?? [];

  return (
    <>
      <nav className="crumbs" aria-label="Breadcrumb">
        <Link to="/">All listings</Link>
        <span aria-hidden="true">/</span>
        <Link to={`/?category=${details.category}`}>{categoryLabel(details.category)}</Link>
      </nav>

      <article className="details">
        <div className="details-media">
          <MediaGallery media={details.media} />
        </div>

        <aside className="buy-box">
          <div className="buy-box-tags">
            <StatusBadge status={details.status} />
            <span className="pill">{conditionLabel(details.condition)}</span>
            <span className="pill">{categoryLabel(details.category)}</span>
          </div>
          <h1>{details.title}</h1>
          <p className="price price-large">{formatPrice(details.price)}</p>

          {deal && details.status === 'ACTIVE' && <DealMeter price={details.price} deal={deal} />}

          <div className="seller">
            <Avatar name={details.owner.name} large />
            <div>
              <strong>{details.owner.name}</strong>
              <span className="muted small">Student on your campus · posted {formatDate(details.createdAt)}</span>
            </div>
          </div>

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
              <Button variant="primary" className="btn-large btn-block" disabled={startChat.isPending} onClick={() => startChat.mutate()}>
                <Icon name="chat" size={18} />
                Chat with seller
              </Button>
              <p className="safety">
                <Icon name="shield" size={16} />
                Meet in a public place on campus, check the item, and pay only when you have it.
              </p>
            </>
          ) : (
            <p className="notice">This item is no longer available.</p>
          )}
        </aside>

        <section className="details-body">
          <h2>About this item</h2>
          <p className="description">{details.description}</p>
          <dl className="facts">
            <dt>Category</dt>
            <dd>{categoryLabel(details.category)}</dd>
            <dt>Condition</dt>
            <dd>{conditionLabel(details.condition)}</dd>
            <dt>Posted</dt>
            <dd>{formatDate(details.createdAt)}</dd>
          </dl>
        </section>
      </article>

      {similar.length > 0 && (
        <section className="similar" aria-labelledby="similar-title">
          <div className="section-head">
            <h2 id="similar-title">You might also like</h2>
            <span className="section-note">Picked by comparing titles and descriptions</span>
          </div>
          <ListingGrid listings={similar} />
        </section>
      )}
    </>
  );
}
