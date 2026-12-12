import { Link } from 'react-router-dom';
import { categoryLabel, conditionLabel } from '../../shared/constants';
import { formatPrice } from '../../shared/format';
import { StatusBadge } from '../../shared/components/StatusBadge';
import type { ListingCard } from '../../shared/types';

/** One listing in a list: photo, title, price and who is selling it. */
export function ListingCardItem({ listing }: { listing: ListingCard }) {
  return (
    <li className="listing-card">
      <Link to={`/listings/${listing.id}`}>
        <div className="listing-card-photo">
          {listing.thumbnailUrl ? (
            <img src={listing.thumbnailUrl} alt="" loading="lazy" />
          ) : (
            <span className="muted small">No photo</span>
          )}
        </div>
        <div className="listing-card-body">
          <h3>{listing.title}</h3>
          <p className="price">{formatPrice(listing.price)}</p>
          <p className="muted small">
            {categoryLabel(listing.category)} · {conditionLabel(listing.condition)}
          </p>
          <p className="muted small">Sold by {listing.ownerName}</p>
          {listing.status !== 'ACTIVE' && <StatusBadge status={listing.status} />}
        </div>
      </Link>
    </li>
  );
}
