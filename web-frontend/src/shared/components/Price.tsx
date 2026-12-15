import { formatPrice } from '../format';

interface PriceProps {
  amount: number;
  size?: 'small' | 'large';
}

/** A price with a small rupee sign in front of the number. Reads as "₹1,400" to a screen reader. */
export function Price({ amount, size }: PriceProps) {
  const text = formatPrice(amount);
  return (
    <span className={`price ${size ? `price-${size}` : ''}`.trim()} aria-label={text}>
      <span className="price-symbol" aria-hidden="true">
        {text.charAt(0)}
      </span>
      <span aria-hidden="true">{text.slice(1)}</span>
    </span>
  );
}
