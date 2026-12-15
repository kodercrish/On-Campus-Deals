import { http } from '../../lib/httpClient';
import type { Category, ListingCard, ListingDetails, ListingInsights, Page, SearchCriteria } from '../../shared/types';

/** The query string for a search. Empty filters are left out. */
export function toQueryString(criteria: SearchCriteria): string {
  const params = new URLSearchParams();
  if (criteria.q) params.set('q', criteria.q);
  if (criteria.category) params.set('category', criteria.category);
  if (criteria.condition) params.set('condition', criteria.condition);
  if (criteria.minPrice) params.set('minPrice', criteria.minPrice);
  if (criteria.maxPrice) params.set('maxPrice', criteria.maxPrice);
  if (criteria.sort !== 'newest') params.set('sort', criteria.sort);
  params.set('page', String(criteria.page));
  return params.toString();
}

export function searchListings(criteria: SearchCriteria): Promise<Page<ListingCard>> {
  return http.get<Page<ListingCard>>(`/api/listings?${toQueryString(criteria)}`);
}

/** The newest few listings of one category, for its card on the front page. */
export function fetchCategoryPreview(category: Category): Promise<Page<ListingCard>> {
  return http.get<Page<ListingCard>>(`/api/listings?category=${category}&size=12`);
}

export function fetchListing(listingId: string): Promise<ListingDetails> {
  return http.get<ListingDetails>(`/api/listings/${listingId}`);
}

/** The signed-in user's own active and sold listings. */
export function fetchMyListings(): Promise<ListingCard[]> {
  return http.get<ListingCard[]>('/api/listings/mine');
}

/** Is the price fair, and which other listings are like this one. */
export function fetchInsights(listingId: string): Promise<ListingInsights> {
  return http.get<ListingInsights>(`/api/listings/${listingId}/insights`);
}

/** For a search: listings about the same thing, even without the searched words. */
export function fetchRelated(q: string, category: Category | ''): Promise<ListingCard[]> {
  const params = new URLSearchParams({ q });
  if (category) params.set('category', category);
  return http.get<ListingCard[]>(`/api/listings/related?${params}`);
}

/** Listings priced well below what the model thinks they are worth. */
export function fetchDeals(limit = 8): Promise<ListingCard[]> {
  return http.get<ListingCard[]>(`/api/listings/deals?limit=${limit}`);
}
