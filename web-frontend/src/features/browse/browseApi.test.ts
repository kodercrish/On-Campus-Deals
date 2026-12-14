import { describe, expect, it } from 'vitest';
import { toQueryString } from './browseApi';

const empty = { q: '', category: '', condition: '', minPrice: '', maxPrice: '', sort: 'newest', page: 0 } as const;

describe('toQueryString', () => {
  it('only has the page when nothing is filtered', () => {
    expect(toQueryString(empty)).toBe('page=0');
  });

  it('includes every filter that is set, with the right names', () => {
    const query = toQueryString({
      q: 'desk lamp',
      category: 'ELECTRONICS',
      condition: 'LIKE_NEW',
      minPrice: '50',
      maxPrice: '300',
      sort: 'price_asc',
      page: 2,
    });

    expect(new URLSearchParams(query).get('q')).toBe('desk lamp');
    expect(Object.fromEntries(new URLSearchParams(query))).toEqual({
      q: 'desk lamp',
      category: 'ELECTRONICS',
      condition: 'LIKE_NEW',
      minPrice: '50',
      maxPrice: '300',
      sort: 'price_asc',
      page: '2',
    });
  });

  it('does not send the default sort', () => {
    expect(toQueryString({ ...empty, sort: 'newest' })).not.toContain('sort');
  });
});
