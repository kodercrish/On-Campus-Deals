import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CATEGORIES, CONDITIONS, SORTS } from '../../shared/constants';
import type { SearchCriteria } from '../../shared/types';

const DEFAULTS: SearchCriteria = {
  q: '',
  category: '',
  condition: '',
  minPrice: '',
  maxPrice: '',
  sort: 'newest',
  page: 0,
};

/** Reads the search from the address, ignoring anything that is not a valid value. */
export function parseCriteria(params: URLSearchParams): SearchCriteria {
  const category = params.get('category');
  const condition = params.get('condition');
  const sort = params.get('sort');
  const page = Number(params.get('page'));
  return {
    q: params.get('q') ?? '',
    category: CATEGORIES.some((c) => c.value === category) ? (category as SearchCriteria['category']) : '',
    condition: CONDITIONS.some((c) => c.value === condition) ? (condition as SearchCriteria['condition']) : '',
    minPrice: asPrice(params.get('minPrice')),
    maxPrice: asPrice(params.get('maxPrice')),
    sort: SORTS.some((s) => s.value === sort) ? (sort as SearchCriteria['sort']) : DEFAULTS.sort,
    page: Number.isInteger(page) && page > 0 ? page : 0,
  };
}

/** The address for a search. Values that are the default are left out to keep it short. */
export function criteriaToParams(criteria: SearchCriteria): URLSearchParams {
  const params = new URLSearchParams();
  if (criteria.q) params.set('q', criteria.q);
  if (criteria.category) params.set('category', criteria.category);
  if (criteria.condition) params.set('condition', criteria.condition);
  if (criteria.minPrice) params.set('minPrice', criteria.minPrice);
  if (criteria.maxPrice) params.set('maxPrice', criteria.maxPrice);
  if (criteria.sort !== DEFAULTS.sort) params.set('sort', criteria.sort);
  if (criteria.page > 0) params.set('page', String(criteria.page));
  return params;
}

function asPrice(value: string | null): string {
  return value !== null && value.trim() !== '' && Number(value) >= 0 && Number.isFinite(Number(value)) ? value.trim() : '';
}

/**
 * The search lives in the address (?q=cycle&category=SPORTS&page=2), so refreshing, the Back
 * button and sharing a link all keep it.
 */
export function useSearchCriteria() {
  const [params, setParams] = useSearchParams();
  const criteria = useMemo(() => parseCriteria(params), [params]);

  const update = useCallback(
    (change: Partial<SearchCriteria>) => {
      const next = { ...criteria, ...change };
      // A new search starts on the first page, unless the page itself was what changed.
      if (!('page' in change)) {
        next.page = 0;
      }
      setParams(criteriaToParams(next));
    },
    [criteria, setParams],
  );

  return [criteria, update] as const;
}
