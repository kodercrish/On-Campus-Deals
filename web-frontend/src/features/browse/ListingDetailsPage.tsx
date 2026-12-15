import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { Price } from '../../shared/components/Price';
import { Spinner } from '../../shared/components/Spinner';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { categoryLabel, conditionLabel } from '../../shared/constants';
import { formatDate } from '../../shared/format';
import { useCurrentUser } from '../auth/AuthProvider';
import { openChat } from '../chat/chatsApi';
import { ListingActions } from '../listings/ListingActions';
import { useListingMutations } from '../listings/useListingMutations';
import { MediaGallery } from '../media/MediaGallery';
import { DealMeter, TypicalPrice, percentFromFair } from './DealMeter';
import { ListingGrid } from './ListingGrid';
import { useInsights, useListing } from './hooks';

/** The description as bullet points: one per sentence. */
export function toBullets(description: string): string[] {
  return description
    .split(/(?<=[.!?])\s+|\n+/)
    .map((part) => part.trim())
    .filter(Boolean);
}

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
  const active = details.status === 'ACTIVE';
  const deal = active ? insights.data?.deal : null;
  const similar = insights.data?.similar ?? [];

  return (
    <div className="details-page">
      <nav className="crumbs" aria-label="Breadcrumb">
        <Link to="/">All listings</Link>
        <span aria-hidden="true">›</span>
        <Link to={`/?category=${details.category}`}>{categoryLabel(details.category)}</Link>
      </nav>

      <article className="details">
        <div className="details-media">
          <MediaGallery media={details.media} />
        </div>

        <div className="details-info">
          <h1>{details.title}</h1>
          <p className="seller-link">Sold by {details.owner.name}, a student on your campus</p>
          <p>
            <StatusBadge status={details.status} /> <span className="pill">{conditionLabel(details.condition)}</span>{' '}
            <span className="pill">{categoryLabel(details.category)}</span>
          </p>
          <hr />
          <div>
            {deal?.rating === 'GREAT' && <span className="discount">-{percentFromFair(details.price, deal.fairPrice)}%</span>}
            <Price amount={details.price} size="large" />
          </div>
          <TypicalPrice deal={deal} />
          {deal && <DealMeter price={details.price} deal={deal} />}
          <hr />
          <dl className="facts">
            <dt>Category</dt>
            <dd>{categoryLabel(details.category)}</dd>
            <dt>Condition</dt>
            <dd>{conditionLabel(details.condition)}</dd>
            <dt>Posted</dt>
            <dd>{formatDate(details.createdAt)}</dd>
          </dl>
          <hr />
          <section className="about">
            <h2>About this item</h2>
            <ul>
              {toBullets(details.description).map((line) => (
                <li key={line}>{line}</li>
              ))}
            </ul>
          </section>
        </div>

        <aside className="buy-box" aria-label="Buy">
          <Price amount={details.price} />
          <p className={active ? 'availability' : 'availability unavailable'}>{active ? 'Available' : 'No longer available'}</p>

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
          ) : active ? (
            <>
              {startChat.isError && <ErrorMessage error={startChat.error} />}
              <Button variant="primary" className="btn-block" disabled={startChat.isPending} onClick={() => startChat.mutate()}>
                <Icon name="chat" size={17} />
                Chat with seller
              </Button>
            </>
          ) : (
            <p className="notice">This item is no longer available.</p>
          )}

          <div className="seller">
            <Avatar name={details.owner.name} />
            <dl>
              <dt>Seller</dt>
              <dd>{details.owner.name}</dd>
              <dt>Pickup</dt>
              <dd>On campus</dd>
              <dt>Payment</dt>
              <dd>Cash or UPI, on pickup</dd>
            </dl>
          </div>
          <p className="safety">
            <Icon name="shield" size={16} />
            Meet in a public place on campus, check the item, and pay only when you have it.
          </p>
        </aside>
      </article>

      {similar.length > 0 && (
        <section className="similar" aria-labelledby="similar-title">
          <h2 id="similar-title">You might also like</h2>
          <ListingGrid listings={similar} className="deals-row" />
        </section>
      )}
    </div>
  );
}
