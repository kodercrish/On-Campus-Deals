import { Link } from 'react-router-dom';
import { ListingGrid } from './ListingGrid';
import { useDeals } from './hooks';

/** "Great deals right now": listings the price model thinks are well under what they are worth. Hidden if there are none. */
export function DealsRow() {
  const deals = useDeals();
  if (!deals.data || deals.data.length === 0) return null;

  return (
    <section className="shelf" aria-labelledby="deals-title">
      <div className="shelf-head">
        <h2 id="deals-title">Great deals right now</h2>
        <span className="muted">Priced well under what similar items sell for</span>
        <Link to="/?sort=price_asc" className="small">
          See all deals
        </Link>
      </div>
      <ListingGrid listings={deals.data} className="deals-row" />
    </section>
  );
}
