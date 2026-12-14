import type { ReactNode } from 'react';
import type { ListingCard } from '../../shared/types';
import { ListingCardItem } from './ListingCardItem';

interface ListingGridProps {
  listings: ListingCard[];
  /** Buttons to show under each card, if any. */
  renderActions?: (listing: ListingCard) => ReactNode;
}

export function ListingGrid({ listings, renderActions }: ListingGridProps) {
  return (
    <ul className="listing-grid">
      {listings.map((listing) => (
        <ListingCardItem key={listing.id} listing={listing} actions={renderActions?.(listing)} />
      ))}
    </ul>
  );
}
