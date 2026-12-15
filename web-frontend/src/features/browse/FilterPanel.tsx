import { useState, type FormEvent } from 'react';
import { Button } from '../../shared/components/Button';
import { CATEGORIES, CONDITIONS } from '../../shared/constants';
import type { SearchCriteria } from '../../shared/types';

interface FilterPanelProps {
  criteria: SearchCriteria;
  onChange: (change: Partial<SearchCriteria>) => void;
}

const PRICE_RANGES = [
  { label: 'Under ₹500', min: '', max: '500' },
  { label: '₹500 to ₹2,000', min: '500', max: '2000' },
  { label: '₹2,000 to ₹10,000', min: '2000', max: '10000' },
  { label: 'Over ₹10,000', min: '10000', max: '' },
];

/** The filter column beside the results. Each option applies at once; a custom price range applies with "Go". */
export function FilterPanel({ criteria, onChange }: FilterPanelProps) {
  const [minPrice, setMinPrice] = useState(criteria.minPrice);
  const [maxPrice, setMaxPrice] = useState(criteria.maxPrice);
  const [applied, setApplied] = useState({ min: criteria.minPrice, max: criteria.maxPrice });

  // The address can change from outside (Back button, shared link): follow it.
  if (applied.min !== criteria.minPrice || applied.max !== criteria.maxPrice) {
    setApplied({ min: criteria.minPrice, max: criteria.maxPrice });
    setMinPrice(criteria.minPrice);
    setMaxPrice(criteria.maxPrice);
  }

  function applyPrice(event: FormEvent) {
    event.preventDefault();
    onChange({ minPrice: minPrice.trim(), maxPrice: maxPrice.trim() });
  }

  return (
    <aside className="filters" aria-label="Filters">
      <section className="filter-group">
        <h2>Category</h2>
        <ul>
          <li>
            <button type="button" className="filter-option" aria-pressed={!criteria.category} onClick={() => onChange({ category: '' })}>
              Any category
            </button>
          </li>
          {CATEGORIES.map((c) => (
            <li key={c.value}>
              <button
                type="button"
                className="filter-option"
                aria-pressed={criteria.category === c.value}
                onClick={() => onChange({ category: c.value })}
              >
                {c.label}
              </button>
            </li>
          ))}
        </ul>
      </section>

      <section className="filter-group">
        <h2>Condition</h2>
        <ul>
          <li>
            <button type="button" className="filter-option" aria-pressed={!criteria.condition} onClick={() => onChange({ condition: '' })}>
              Any condition
            </button>
          </li>
          {CONDITIONS.map((c) => (
            <li key={c.value}>
              <button
                type="button"
                className="filter-option"
                aria-pressed={criteria.condition === c.value}
                onClick={() => onChange({ condition: c.value })}
              >
                {c.label}
              </button>
            </li>
          ))}
        </ul>
      </section>

      <section className="filter-group">
        <h2>Price</h2>
        <ul>
          {PRICE_RANGES.map((range) => (
            <li key={range.label}>
              <button
                type="button"
                className="filter-option"
                aria-pressed={criteria.minPrice === range.min && criteria.maxPrice === range.max}
                onClick={() => onChange({ minPrice: range.min, maxPrice: range.max })}
              >
                {range.label}
              </button>
            </li>
          ))}
        </ul>
        <form className="price-range" onSubmit={applyPrice}>
          <input
            type="number"
            min="0"
            inputMode="decimal"
            aria-label="Minimum price"
            placeholder="₹ Min"
            value={minPrice}
            onChange={(e) => setMinPrice(e.target.value)}
          />
          <input
            type="number"
            min="0"
            inputMode="decimal"
            aria-label="Maximum price"
            placeholder="₹ Max"
            value={maxPrice}
            onChange={(e) => setMaxPrice(e.target.value)}
          />
          <Button type="submit">Go</Button>
        </form>
      </section>
    </aside>
  );
}
