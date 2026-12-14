import { useState } from 'react';
import { Button } from '../../shared/components/Button';
import { Icon } from '../../shared/components/Icon';
import { formatPrice } from '../../shared/format';
import type { PriceSuggestion, PriceSuggestionInput } from '../../shared/types';

interface PriceHintProps {
  /** What the form has so far; null until the title, category and condition are filled in. */
  input: PriceSuggestionInput | null;
  /** Asks for a suggestion. Failures are treated as "no suggestion". */
  onSuggest: (input: PriceSuggestionInput) => Promise<PriceSuggestion>;
  onUse: (price: number) => void;
}

type State = { kind: 'idle' } | { kind: 'loading' } | { kind: 'none' } | { kind: 'found'; suggestion: PriceSuggestion };

/** "Suggest a price": shows a price and range from the ML service, and lets the seller take it. */
export function PriceHint({ input, onSuggest, onUse }: PriceHintProps) {
  const [state, setState] = useState<State>({ kind: 'idle' });

  async function ask() {
    if (!input) return;
    setState({ kind: 'loading' });
    try {
      const suggestion = await onSuggest(input);
      setState(suggestion.available && suggestion.suggestedPrice != null ? { kind: 'found', suggestion } : { kind: 'none' });
    } catch {
      setState({ kind: 'none' });   // a price hint is a nicety: never an error
    }
  }

  return (
    <div className="ai-hint price-hint">
      <Icon name="zap" size={20} />
      <div>
        <Button disabled={!input || state.kind === 'loading'} onClick={() => void ask()}>
          {state.kind === 'loading' ? 'Thinking…' : 'Suggest a price'}
        </Button>
      </div>
      {!input && <span className="muted small"> Fill in the title, category and condition first.</span>}
      {state.kind === 'none' && <span className="muted small"> No suggestion available right now.</span>}
      {state.kind === 'found' && (
        <p role="status" className="small">
          Similar items usually sell for about <strong>{formatPrice(state.suggestion.suggestedPrice!)}</strong>
          {state.suggestion.low != null && state.suggestion.high != null && (
            <> ({formatPrice(state.suggestion.low)} to {formatPrice(state.suggestion.high)})</>
          )}
          .{' '}
          <Button variant="link" onClick={() => onUse(state.suggestion.suggestedPrice!)}>
            Use this price
          </Button>
        </p>
      )}
    </div>
  );
}
