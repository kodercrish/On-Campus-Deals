import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CategoryHint } from './CategoryHint';

const guess = (category: string | null, confidence: number | null, available = true) => ({ available, category, confidence }) as never;

describe('CategoryHint', () => {
  beforeEach(() => vi.useFakeTimers({ shouldAdvanceTime: true }));
  afterEach(() => vi.useRealTimers());

  async function settle() {
    await vi.advanceTimersByTimeAsync(800);
  }

  it('waits until the seller stops typing, then offers the category', async () => {
    const onSuggest = vi.fn().mockResolvedValue(guess('CYCLES', 0.93));
    const onUse = vi.fn();
    render(<CategoryHint title="Hero cycle" description="" current="" onSuggest={onSuggest} onUse={onUse} />);

    expect(onSuggest).not.toHaveBeenCalled();
    await settle();

    expect(onSuggest).toHaveBeenCalledWith('Hero cycle', '');
    expect(await screen.findByText(/Cycles\./)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Use this category' }));
    expect(onUse).toHaveBeenCalledWith('CYCLES');
  });

  it('does not ask for a title that is still just a letter or two', async () => {
    const onSuggest = vi.fn();
    render(<CategoryHint title="He" description="" current="" onSuggest={onSuggest} onUse={vi.fn()} />);

    await settle();

    expect(onSuggest).not.toHaveBeenCalled();
  });

  it('keeps quiet when the model is not sure', async () => {
    const onSuggest = vi.fn().mockResolvedValue(guess('OTHER', 0.31));
    render(<CategoryHint title="Yamaha guitar" description="" current="" onSuggest={onSuggest} onUse={vi.fn()} />);

    await settle();

    expect(onSuggest).toHaveBeenCalled();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('keeps quiet when the seller already chose that category', async () => {
    const onSuggest = vi.fn().mockResolvedValue(guess('CYCLES', 0.95));
    render(<CategoryHint title="Hero cycle" description="" current="CYCLES" onSuggest={onSuggest} onUse={vi.fn()} />);

    await settle();

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('treats a failed request as no hint, never as an error', async () => {
    const onSuggest = vi.fn().mockRejectedValue(new Error('down'));
    render(<CategoryHint title="Hero cycle" description="" current="" onSuggest={onSuggest} onUse={vi.fn()} />);

    await settle();

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('keeps quiet when the service has no guess', async () => {
    const onSuggest = vi.fn().mockResolvedValue(guess(null, null, false));
    render(<CategoryHint title="Hero cycle" description="" current="" onSuggest={onSuggest} onUse={vi.fn()} />);

    await settle();

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });
});
