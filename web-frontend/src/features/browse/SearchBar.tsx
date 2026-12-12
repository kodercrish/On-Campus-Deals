import { useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../shared/components/Button';

interface SearchBarProps {
  value: string;
  onSearch: (text: string) => void;
}

export function SearchBar({ value, onSearch }: SearchBarProps) {
  const [text, setText] = useState(value);

  // Back/Forward or a shared link can change the search from outside.
  useEffect(() => setText(value), [value]);

  function submit(event: FormEvent) {
    event.preventDefault();
    onSearch(text.trim());
  }

  return (
    <form className="search-bar" role="search" onSubmit={submit}>
      <input
        type="search"
        aria-label="Search listings"
        placeholder="Search for books, cycles, lamps…"
        value={text}
        onChange={(event) => setText(event.target.value)}
      />
      <Button type="submit" variant="primary">
        Search
      </Button>
    </form>
  );
}
