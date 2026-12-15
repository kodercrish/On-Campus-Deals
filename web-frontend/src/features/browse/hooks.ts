import { keepPreviousData, useQuery } from '@tanstack/react-query';
import type { Category, SearchCriteria } from '../../shared/types';
import { fetchCategoryPreview, fetchDeals, fetchRelated, fetchInsights, fetchListing, fetchMyListings, searchListings } from './browseApi';

/** The listings for a search. The previous page stays on screen while the next one loads. */
export function useListingSearch(criteria: SearchCriteria) {
  return useQuery({
    queryKey: ['listings', criteria],
    queryFn: () => searchListings(criteria),
    placeholderData: keepPreviousData,
  });
}

export function useListing(listingId: string) {
  return useQuery({ queryKey: ['listing', listingId], queryFn: () => fetchListing(listingId) });
}

export function useMyListings() {
  return useQuery({ queryKey: ['my-listings'], queryFn: fetchMyListings });
}

/** Price rating and similar listings. Nice to have: a failure just means nothing is shown. */
export function useInsights(listingId: string) {
  return useQuery({ queryKey: ['insights', listingId], queryFn: () => fetchInsights(listingId), retry: false, staleTime: 60_000 });
}

/** Related to a search. Nice to have: off when there is no search, and a failure just shows nothing. */
export function useRelated(q: string, category: Category | '') {
  return useQuery({
    queryKey: ['related', q, category],
    queryFn: () => fetchRelated(q, category),
    enabled: q.trim() !== '',
    retry: false,
    staleTime: 60_000,
  });
}

export function useDeals() {
  return useQuery({ queryKey: ['deals'], queryFn: () => fetchDeals(8), retry: false, staleTime: 60_000 });
}

/** A few of the newest listings in one category, for its card on the front page. */
export function useCategoryPreview(category: Category) {
  return useQuery({
    queryKey: ['category-preview', category],
    queryFn: () => fetchCategoryPreview(category),
    staleTime: 60_000,
  });
}
