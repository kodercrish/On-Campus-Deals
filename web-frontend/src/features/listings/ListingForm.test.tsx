import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { ListingForm } from './ListingForm';

async function fillIn(values: { title?: string; description?: string; price?: string; category?: string; condition?: string }) {
  if (values.title) await userEvent.type(screen.getByLabelText('Title'), values.title);
  if (values.description) await userEvent.type(screen.getByLabelText('Description'), values.description);
  if (values.price) await userEvent.type(screen.getByLabelText('Price (₹)'), values.price);
  if (values.category) await userEvent.selectOptions(screen.getByLabelText('Category'), values.category);
  if (values.condition) await userEvent.selectOptions(screen.getByLabelText('Condition'), values.condition);
}

describe('ListingForm', () => {
  it('sends the filled-in values, trimmed and with a numeric price', async () => {
    const onSubmit = vi.fn();
    render(<ListingForm submitLabel="Post listing" onSubmit={onSubmit} />);

    await fillIn({ title: '  Hero cycle ', description: 'Barely used', price: '3500.50', category: 'CYCLES', condition: 'LIKE_NEW' });
    await userEvent.click(screen.getByRole('button', { name: 'Post listing' }));

    expect(onSubmit).toHaveBeenCalledWith({
      title: 'Hero cycle',
      description: 'Barely used',
      price: 3500.5,
      category: 'CYCLES',
      condition: 'LIKE_NEW',
    });
  });

  it('does not submit an empty form and says what is missing', async () => {
    const onSubmit = vi.fn();
    render(<ListingForm submitLabel="Post listing" onSubmit={onSubmit} />);

    await userEvent.click(screen.getByRole('button', { name: 'Post listing' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Give your listing a title.')).toBeInTheDocument();
    expect(screen.getByText('Enter a price.')).toBeInTheDocument();
    expect(screen.getByText('Choose a category.')).toBeInTheDocument();
    expect(screen.getByLabelText('Title')).toHaveAttribute('aria-invalid', 'true');
  });

  it('clears a complaint as soon as the field is fixed', async () => {
    render(<ListingForm submitLabel="Post listing" onSubmit={vi.fn()} />);
    await userEvent.click(screen.getByRole('button', { name: 'Post listing' }));

    await userEvent.type(screen.getByLabelText('Title'), 'Lamp');

    expect(screen.queryByText('Give your listing a title.')).not.toBeInTheDocument();
    expect(screen.getByText('Enter a price.')).toBeInTheDocument();
  });

  it('starts with the values of the listing being edited', () => {
    render(
      <ListingForm
        submitLabel="Save changes"
        onSubmit={vi.fn()}
        initial={{ title: 'Desk lamp', description: 'Bright', price: 250, category: 'ELECTRONICS', condition: 'USED' }}
      />,
    );

    expect(screen.getByLabelText('Title')).toHaveValue('Desk lamp');
    expect(screen.getByLabelText('Price (₹)')).toHaveValue('250');
    expect(screen.getByLabelText('Category')).toHaveValue('ELECTRONICS');
  });

  it('shows what the server said when saving failed', () => {
    render(
      <ListingForm submitLabel="Save" onSubmit={vi.fn()} error={new ApiError(409, 'LISTING_NOT_EDITABLE', 'Only an active listing can be changed.')} />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent('Only an active listing can be changed.');
  });

  it('cannot be submitted twice while it is saving', () => {
    render(<ListingForm submitLabel="Save" busy onSubmit={vi.fn()} />);

    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled();
  });
});
