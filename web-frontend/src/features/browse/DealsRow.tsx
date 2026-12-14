import { Icon } from '../../shared/components/Icon';
import { ListingGrid } from './ListingGrid';
import { useDeals } from './hooks';

/** "Great deals right now": listings the price model thinks are well under what they are worth. Hidden if there are none. */
export function DealsRow() {
  const deals = useDeals();
  if (!deals.data || deals.data.length === 0) return null;

  return (
    <section className="section" aria-labelledby="deals-title">
      <div className="section-head">
        <h2 id="deals-title">
          <Icon name="zap" size={20} />
          Great deals right now
        </h2>
        <span className="section-note">Priced well under what similar items sell for</span>
      </div>
      <ListingGrid listings={deals.data} className="deals-row" />
    </section>
  );
}
