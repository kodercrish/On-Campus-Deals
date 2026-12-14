import { useEffect, useState } from 'react';
import { Button } from '../../shared/components/Button';
import { CATEGORY_EMOJI, categoryLabel } from '../../shared/constants';
import type { Category, CategorySuggestion } from '../../shared/types';

/** Below this the model is guessing, and a wrong hint is worse than none. */
export const MIN_CONFIDENCE = 0.6;
const PAUSE_MS = 700;

interface CategoryHintProps {
  title: string;
  description: string;
  /** The category the seller has picked, if any. */
  current: Category | '';
  onSuggest: (title: string, description: string) => Promise<CategorySuggestion>;
  onUse: (category: Category) => void;
}

/** "Looks like Books": a guess at the category once the seller has stopped typing the title. */
export function CategoryHint({ title, description, current, onSuggest, onUse }: CategoryHintProps) {
  const [guess, setGuess] = useState<Category | null>(null);
  const typed = title.trim();

  useEffect(() => {
    if (typed.length < 3) return;
    const timer = setTimeout(() => {
      onSuggest(typed, description.trim()).then(
        (found) => setGuess(found.available && found.category && (found.confidence ?? 0) >= MIN_CONFIDENCE ? found.category : null),
        () => setGuess(null),   // a hint is a nicety: never an error
      );
    }, PAUSE_MS);
    return () => clearTimeout(timer);
  }, [typed, description, onSuggest]);

  if (typed.length < 3 || !guess || guess === current) return null;
  return (
    <p className="category-hint" role="status">
      <span className="muted">Looks like</span>
      <strong>
        {CATEGORY_EMOJI[guess]} {categoryLabel(guess)}.
      </strong>
      <Button variant="link" onClick={() => onUse(guess)}>
        Use this category
      </Button>
    </p>
  );
}
