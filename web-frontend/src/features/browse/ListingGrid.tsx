import type { ReactNode } from 'react';
import type { ListingCard } from '../../shared/types';
import { ListingCardItem } from './ListingCardItem';

interface ListingGridProps {
  listings: ListingCard[];
  /** Buttons to show under each card, if any. */
  renderActions?: (listing: ListingCard) => ReactNode;
  className?: string;
}

export function ListingGrid({ listings, renderActions, className = '' }: ListingGridProps) {
  return (
    <ul className={`listing-grid ${className}`.trim()}>
      {listings.map((listing) => (
        <ListingCardItem key={listing.id} listing={listing} actions={renderActions?.(listing)} />
      ))}
    </ul>
  );
}
