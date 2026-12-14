import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { PriceSuggestionInput } from '../../shared/types';
import { ListingForm } from './ListingForm';
import { PriceHint } from './PriceHint';

const input: PriceSuggestionInput = { title: 'Hero cycle', description: 'Used', category: 'CYCLES', condition: 'USED' };
const found = { available: true, suggestedPrice: 4140, low: 3380, high: 4890 };

describe('PriceHint', () => {
  it('cannot be used until the form says what is being sold', () => {
    render(<PriceHint input={null} onSuggest={vi.fn()} onUse={vi.fn()} />);

    expect(screen.getByRole('button', { name: 'Suggest a price' })).toBeDisabled();
    expect(screen.getByText(/Fill in the title, category and condition/)).toBeInTheDocument();
  });

  it('shows the suggestion with its range and lets the seller take it', async () => {
    const onSuggest = vi.fn().mockResolvedValue(found);
    const onUse = vi.fn();
    render(<PriceHint input={input} onSuggest={onSuggest} onUse={onUse} />);

    await userEvent.click(screen.getByRole('button', { name: 'Suggest a price' }));

    const note = await screen.findByRole('status');
    expect(onSuggest).toHaveBeenCalledWith(input);
    expect(note).toHaveTextContent('₹4,140.00');
    expect(note).toHaveTextContent('₹3,380.00 to ₹4,890.00');
    await userEvent.click(screen.getByRole('button', { name: 'Use this price' }));
    expect(onUse).toHaveBeenCalledWith(4140);
  });

  it('says there is no suggestion when the service has none', async () => {
    const none = { available: false, suggestedPrice: null, low: null, high: null };
    render(<PriceHint input={input} onSuggest={vi.fn().mockResolvedValue(none)} onUse={vi.fn()} />);

    await userEvent.click(screen.getByRole('button', { name: 'Suggest a price' }));

    expect(await screen.findByText('No suggestion available right now.')).toBeInTheDocument();
  });

  it('treats a failed request as no suggestion, never as an error', async () => {
    render(<PriceHint input={input} onSuggest={vi.fn().mockRejectedValue(new Error('down'))} onUse={vi.fn()} />);

    await userEvent.click(screen.getByRole('button', { name: 'Suggest a price' }));

    expect(await screen.findByText('No suggestion available right now.')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

describe('ListingForm with the price hint', () => {
  async function fillIn() {
    await userEvent.type(screen.getByLabelText('Title'), 'Hero cycle');
    await userEvent.selectOptions(screen.getByLabelText('Category'), 'CYCLES');
    await userEvent.selectOptions(screen.getByLabelText('Condition'), 'USED');
  }

  it('has no hint button unless the page offers one', () => {
    render(<ListingForm submitLabel="Post" onSubmit={vi.fn()} />);

    expect(screen.queryByRole('button', { name: 'Suggest a price' })).not.toBeInTheDocument();
  });

  it('sends what the form has so far and puts the chosen price in the price field', async () => {
    const onSuggestPrice = vi.fn().mockResolvedValue(found);
    render(<ListingForm submitLabel="Post" onSubmit={vi.fn()} onSuggestPrice={onSuggestPrice} />);
    expect(screen.getByRole('button', { name: 'Suggest a price' })).toBeDisabled();
    await fillIn();
    await userEvent.type(screen.getByLabelText('Description'), '  Barely used ');

    await userEvent.click(screen.getByRole('button', { name: 'Suggest a price' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Use this price' }));

    expect(onSuggestPrice).toHaveBeenCalledWith({
      title: 'Hero cycle',
      description: 'Barely used',
      category: 'CYCLES',
      condition: 'USED',
    });
    expect(screen.getByLabelText('Price (₹)')).toHaveValue('4140');
  });
});
