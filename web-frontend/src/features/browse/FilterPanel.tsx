import { useState, type FormEvent } from 'react';
import { Button } from '../../shared/components/Button';
import { CATEGORIES, CONDITIONS, SORTS } from '../../shared/constants';
import type { Category, Condition, SearchCriteria, SortKey } from '../../shared/types';

interface FilterPanelProps {
  criteria: SearchCriteria;
  onChange: (change: Partial<SearchCriteria>) => void;
}

/** Category, condition and sort apply at once; the price range applies when asked. */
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
    <form className="filters" onSubmit={applyPrice}>
      <label className="field">
        <span>Category</span>
        <select value={criteria.category} onChange={(e) => onChange({ category: e.target.value as Category | '' })}>
          <option value="">All categories</option>
          {CATEGORIES.map((c) => (
            <option key={c.value} value={c.value}>
              {c.label}
            </option>
          ))}
        </select>
      </label>

      <label className="field">
        <span>Condition</span>
        <select value={criteria.condition} onChange={(e) => onChange({ condition: e.target.value as Condition | '' })}>
          <option value="">Any condition</option>
          {CONDITIONS.map((c) => (
            <option key={c.value} value={c.value}>
              {c.label}
            </option>
          ))}
        </select>
      </label>

      <div className="field">
        <span>Price (₹)</span>
        <div className="price-range">
          <input
            type="number"
            min="0"
            inputMode="decimal"
            aria-label="Minimum price"
            placeholder="Min"
            value={minPrice}
            onChange={(e) => setMinPrice(e.target.value)}
          />
          <input
            type="number"
            min="0"
            inputMode="decimal"
            aria-label="Maximum price"
            placeholder="Max"
            value={maxPrice}
            onChange={(e) => setMaxPrice(e.target.value)}
          />
          <Button type="submit">Apply</Button>
        </div>
      </div>

      <label className="field">
        <span>Sort by</span>
        <select value={criteria.sort} onChange={(e) => onChange({ sort: e.target.value as SortKey })}>
          {SORTS.map((s) => (
            <option key={s.value} value={s.value}>
              {s.label}
            </option>
          ))}
        </select>
      </label>
    </form>
  );
}
