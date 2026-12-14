import { http } from '../../lib/httpClient';
import type { CategorySuggestion, ListingInput, ListingResponse, PriceSuggestion, PriceSuggestionInput } from '../../shared/types';

export function createListing(input: ListingInput): Promise<ListingResponse> {
  return http.post<ListingResponse>('/api/listings', input);
}

export function updateListing(listingId: string, input: ListingInput): Promise<ListingResponse> {
  return http.put<ListingResponse>(`/api/listings/${listingId}`, input);
}

export function markSold(listingId: string): Promise<ListingResponse> {
  return http.post<ListingResponse>(`/api/listings/${listingId}/sold`);
}

/** The deal fell through: the listing goes back on sale. */
export function relist(listingId: string): Promise<ListingResponse> {
  return http.post<ListingResponse>(`/api/listings/${listingId}/relist`);
}

export function removeListing(listingId: string): Promise<void> {
  return http.delete<void>(`/api/listings/${listingId}`);
}

/** A price hint for the sell form. */
export function fetchPriceSuggestion(input: PriceSuggestionInput): Promise<PriceSuggestion> {
  return http.post<PriceSuggestion>('/api/listings/price-suggestion', input);
}

/** A category guess for the sell form, from what the seller has typed. */
export function fetchCategorySuggestion(title: string, description: string): Promise<CategorySuggestion> {
  return http.post<CategorySuggestion>('/api/listings/category-suggestion', { title, description });
}
