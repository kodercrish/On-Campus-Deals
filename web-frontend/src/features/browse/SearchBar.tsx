import { useState, type FormEvent } from 'react';
import { Icon } from '../../shared/components/Icon';

interface SearchBarProps {
  value: string;
  onSearch: (text: string) => void;
}

export function SearchBar({ value, onSearch }: SearchBarProps) {
  const [text, setText] = useState(value);
  const [shown, setShown] = useState(value);

  // Back/Forward or a shared link can change the search from outside: follow it.
  if (value !== shown) {
    setShown(value);
    setText(value);
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    onSearch(text.trim());
  }

  return (
    <form className="search-bar" role="search" onSubmit={submit}>
      <input
        type="search"
        aria-label="Search listings"
        placeholder="Search books, cycles, laptops, hoodies…"
        value={text}
        onChange={(event) => setText(event.target.value)}
      />
      <button type="submit" className="search-submit">
        <Icon name="search" size={17} />
        Search
      </button>
    </form>
  );
}
