import { describe, expect, it } from 'vitest';
import { toFormValues, toListingInput, validateListing, type ListingFormValues } from './listingValidation';

const valid: ListingFormValues = {
  title: 'Hero cycle',
  description: 'Barely used, 21 gears',
  price: '3500',
  category: 'CYCLES',
  condition: 'LIKE_NEW',
};

describe('validateListing', () => {
  it('has no errors for a good listing', () => {
    expect(validateListing(valid)).toEqual({});
  });

  it('asks for every missing field', () => {
    const errors = validateListing({ title: '  ', description: '', price: '', category: '', condition: '' });

    expect(Object.keys(errors).sort()).toEqual(['category', 'condition', 'description', 'price', 'title']);
  });

  it('limits the title to 120 characters', () => {
    expect(validateListing({ ...valid, title: 'x'.repeat(120) })).toEqual({});
    expect(validateListing({ ...valid, title: 'x'.repeat(121) }).title).toContain('120');
  });

  it('limits the description to 4000 characters', () => {
    expect(validateListing({ ...valid, description: 'x'.repeat(4001) }).description).toContain('4000');
  });

  it('accepts free items and prices with up to two decimals', () => {
    expect(validateListing({ ...valid, price: '0' })).toEqual({});
    expect(validateListing({ ...valid, price: '99.5' })).toEqual({});
    expect(validateListing({ ...valid, price: '99.55' })).toEqual({});
  });

  it('refuses prices that are negative, have too many decimals or are not numbers', () => {
    expect(validateListing({ ...valid, price: '-1' }).price).toContain('negative');
    expect(validateListing({ ...valid, price: '10.999' }).price).toContain('two decimal');
    expect(validateListing({ ...valid, price: 'abc' }).price).toBeDefined();
    expect(validateListing({ ...valid, price: '1e3' }).price).toBeDefined();
  });

  it('refuses a price too big for the database', () => {
    expect(validateListing({ ...valid, price: '100000000' }).price).toContain('too high');
  });
});

describe('toListingInput', () => {
  it('trims the text and turns the price into a number', () => {
    expect(toListingInput({ ...valid, title: '  Hero cycle ', price: '3500.50' })).toEqual({
      title: 'Hero cycle',
      description: 'Barely used, 21 gears',
      price: 3500.5,
      category: 'CYCLES',
      condition: 'LIKE_NEW',
    });
  });
});

describe('toFormValues', () => {
  it('starts empty for a new listing', () => {
    expect(toFormValues()).toEqual({ title: '', description: '', price: '', category: '', condition: '' });
  });

  it('fills the form from an existing listing', () => {
    expect(toFormValues({ title: 'Lamp', description: 'Bright', price: 250, category: 'ELECTRONICS', condition: 'USED' }))
      .toEqual({ title: 'Lamp', description: 'Bright', price: '250', category: 'ELECTRONICS', condition: 'USED' });
  });
});
