import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { Avatar } from '../../shared/components/Avatar';
import { Price } from '../../shared/components/Price';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { categoryLabel, conditionLabel } from '../../shared/constants';
import type { ListingCard } from '../../shared/types';
import { DealBadge, TypicalPrice } from './DealMeter';

interface ListingCardItemProps {
  listing: ListingCard;
  /** Extra buttons under the card, e.g. "Mark as sold" on My listings. */
  actions?: ReactNode;
}

/** One listing in a list: photo, title, price and who is selling it. */
export function ListingCardItem({ listing, actions }: ListingCardItemProps) {
  const unavailable = listing.status !== 'ACTIVE';
  return (
    <li className="listing-card">
      <Link to={`/listings/${listing.id}`}>
        <div className="listing-card-photo">
          {listing.thumbnailUrl ? (
            <img src={listing.thumbnailUrl} alt="" loading="lazy" />
          ) : (
            <span className="no-photo">No photo</span>
          )}
          {unavailable && <span className="sold-ribbon">{listing.status === 'SOLD' ? 'Sold' : 'Removed'}</span>}
        </div>
        <div className="listing-card-body">
          <h3>{listing.title}</h3>
          <DealBadge price={listing.price} deal={listing.deal} />
          <Price amount={listing.price} />
          <TypicalPrice deal={listing.deal} />
          <div className="listing-card-meta">
            <span className="pill">{conditionLabel(listing.condition)}</span>
            <span className="pill">{categoryLabel(listing.category)}</span>
          </div>
          <p className="listing-card-seller">
            <Avatar name={listing.ownerName} />
            <span>Sold by {listing.ownerName}</span>
          </p>
          {unavailable && (
            <span className="visually-hidden">
              <StatusBadge status={listing.status} />
            </span>
          )}
        </div>
      </Link>
      {actions && <div className="listing-card-actions">{actions}</div>}
    </li>
  );
}
