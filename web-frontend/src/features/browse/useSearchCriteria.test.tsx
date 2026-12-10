import { act, renderHook } from '@testing-library/react';
import type { ReactNode } from 'react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { criteriaToParams, parseCriteria, useSearchCriteria } from './useSearchCriteria';

describe('parseCriteria', () => {
  it('reads every part of the search from the address', () => {
    const criteria = parseCriteria(
      new URLSearchParams('q=cycle&category=SPORTS&condition=USED&minPrice=100&maxPrice=2500.50&sort=price_asc&page=2'),
    );

    expect(criteria).toEqual({
      q: 'cycle',
      category: 'SPORTS',
      condition: 'USED',
      minPrice: '100',
      maxPrice: '2500.50',
      sort: 'price_asc',
      page: 2,
    });
  });

  it('uses the defaults for an empty address', () => {
    expect(parseCriteria(new URLSearchParams(''))).toEqual({
      q: '',
      category: '',
      condition: '',
      minPrice: '',
      maxPrice: '',
      sort: 'newest',
      page: 0,
    });
  });

  it('ignores values that make no sense', () => {
    const criteria = parseCriteria(
      new URLSearchParams('category=SPACESHIPS&condition=BROKEN&sort=random&page=-3&minPrice=abc&maxPrice=-5'),
    );

    expect(criteria).toMatchObject({ category: '', condition: '', sort: 'newest', page: 0, minPrice: '', maxPrice: '' });
  });

  it('ignores a page that is not a whole number', () => {
    expect(parseCriteria(new URLSearchParams('page=1.5')).page).toBe(0);
    expect(parseCriteria(new URLSearchParams('page=two')).page).toBe(0);
  });
});

describe('criteriaToParams', () => {
  it('leaves out everything that is a default', () => {
    const params = criteriaToParams({
      q: '',
      category: '',
      condition: '',
      minPrice: '',
      maxPrice: '',
      sort: 'newest',
      page: 0,
    });

    expect(params.toString()).toBe('');
  });

  it('round-trips a full search', () => {
    const original = parseCriteria(new URLSearchParams('q=lamp&category=ELECTRONICS&sort=price_desc&page=3'));

    expect(parseCriteria(criteriaToParams(original))).toEqual(original);
  });
});

describe('useSearchCriteria', () => {
  function setUp(route: string) {
    const wrapper = ({ children }: { children: ReactNode }) => (
      <MemoryRouter initialEntries={[route]}>{children}</MemoryRouter>
    );
    return renderHook(() => ({ search: useSearchCriteria(), location: useLocation() }), { wrapper });
  }

  it('reads the search from the address', () => {
    const { result } = setUp('/?q=cycle&page=2');

    expect(result.current.search[0]).toMatchObject({ q: 'cycle', page: 2 });
  });

  it('writes a change back to the address', () => {
    const { result } = setUp('/?q=cycle');

    act(() => result.current.search[1]({ category: 'SPORTS' }));

    expect(result.current.location.search).toBe('?q=cycle&category=SPORTS');
  });

  it('goes back to the first page when the search changes', () => {
    const { result } = setUp('/?q=cycle&page=4');

    act(() => result.current.search[1]({ q: 'lamp' }));

    expect(result.current.location.search).toBe('?q=lamp');
  });

  it('keeps the search when only the page changes', () => {
    const { result } = setUp('/?q=cycle');

    act(() => result.current.search[1]({ page: 2 }));

    expect(result.current.location.search).toBe('?q=cycle&page=2');
  });
});
