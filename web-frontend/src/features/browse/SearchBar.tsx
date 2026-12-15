import { useState, type FormEvent } from 'react';
import { Icon } from '../../shared/components/Icon';
import { CATEGORIES } from '../../shared/constants';
import type { Category } from '../../shared/types';

interface SearchBarProps {
  value: string;
  category: Category | '';
  onSearch: (text: string, category: Category | '') => void;
}

/** The search in the header: a category to search in, the words, and the button. */
export function SearchBar({ value, category, onSearch }: SearchBarProps) {
  const [text, setText] = useState(value);
  const [scope, setScope] = useState<Category | ''>(category);
  const [shown, setShown] = useState({ value, category });

  // Back/Forward or a shared link can change the search from outside: follow it.
  if (value !== shown.value || category !== shown.category) {
    setShown({ value, category });
    setText(value);
    setScope(category);
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    onSearch(text.trim(), scope);
  }

  return (
    <form className="search-bar" role="search" onSubmit={submit}>
      <select aria-label="Search in" value={scope} onChange={(event) => setScope(event.target.value as Category | '')}>
        <option value="">All</option>
        {CATEGORIES.map((c) => (
          <option key={c.value} value={c.value}>
            {c.label}
          </option>
        ))}
      </select>
      <input
        type="search"
        aria-label="Search listings"
        placeholder="Search OnCampus Deals"
        value={text}
        onChange={(event) => setText(event.target.value)}
      />
      <button type="submit" className="search-submit" aria-label="Search">
        <Icon name="search" size={22} />
      </button>
    </form>
  );
}
