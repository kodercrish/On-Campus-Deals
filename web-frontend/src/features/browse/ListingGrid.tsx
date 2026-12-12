import type { ListingCard } from '../../shared/types';
import { ListingCardItem } from './ListingCardItem';

export function ListingGrid({ listings }: { listings: ListingCard[] }) {
  return (
    <ul className="listing-grid">
      {listings.map((listing) => (
        <ListingCardItem key={listing.id} listing={listing} />
      ))}
    </ul>
  );
}
