import { formatPrice } from '../../shared/format';
import { Icon } from '../../shared/components/Icon';
import type { Deal } from '../../shared/types';

/** How far below or above the fair price an asking price is, as a whole percentage. */
export function percentFromFair(price: number, fairPrice: number): number {
  return Math.abs(Math.round((1 - price / fairPrice) * 100));
}

/** "-25%  Great deal" on a card. Only the good news is shown there. */
export function DealBadge({ price, deal }: { price: number; deal?: Deal | null }) {
  if (!deal || deal.rating !== 'GREAT') return null;
  return (
    <span className="deal-line" aria-label={`Great deal, ${percentFromFair(price, deal.fairPrice)}% below what similar items sell for`}>
      <span className="deal-badge" aria-hidden="true">
        -{percentFromFair(price, deal.fairPrice)}%
      </span>
      <span className="deal-label" aria-hidden="true">
        Great deal
      </span>
    </span>
  );
}

/** "Typical price: ₹1,920" struck through, under the price of a great deal. */
export function TypicalPrice({ deal }: { deal?: Deal | null }) {
  if (!deal || deal.rating !== 'GREAT') return null;
  return (
    <span className="price-was">
      Typical price:<s>{formatPrice(deal.fairPrice)}</s>
    </span>
  );
}

const COPY = {
  GREAT: { title: 'Great deal', tone: 'good' },
  FAIR: { title: 'Fair price', tone: '' },
  HIGH: { title: 'Priced above similar items', tone: 'high' },
} as const;

/** On the details page: where the asking price sits against what the model thinks the item is worth. */
export function DealMeter({ price, deal }: { price: number; deal: Deal }) {
  const copy = COPY[deal.rating];
  const percent = percentFromFair(price, deal.fairPrice);
  // 0.5x the fair price is the left end, 1.5x the right end, the fair price is in the middle.
  const position = Math.min(Math.max(((price / deal.fairPrice - 0.5) / 1) * 100, 4), 96);

  let sentence = `In line with what similar items sell for (about ${formatPrice(deal.fairPrice)}).`;
  if (deal.rating === 'GREAT') sentence = `${percent}% below what similar items sell for (about ${formatPrice(deal.fairPrice)}).`;
  if (deal.rating === 'HIGH') sentence = `${percent}% above what similar items sell for (about ${formatPrice(deal.fairPrice)}). Worth asking for less.`;

  return (
    <section className="deal-meter" aria-label="Price check">
      <div className={`deal-meter-title ${copy.tone}`}>
        <Icon name="zap" size={16} />
        {copy.title}
      </div>
      <p>{sentence}</p>
      <div className="deal-track" aria-hidden="true">
        <span className="deal-marker" style={{ left: `${position}%` }} />
      </div>
      <div className="deal-scale" aria-hidden="true">
        <span>Below market</span>
        <span>Fair</span>
        <span>Above market</span>
      </div>
    </section>
  );
}
