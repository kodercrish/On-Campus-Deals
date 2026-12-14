import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { ListingInput } from '../../shared/types';
import { createListing, markSold, relist, removeListing, updateListing } from './listingsApi';

/** The changes a seller can make. After each one, everything that shows the listing is refreshed. */
export function useListingMutations() {
  const queryClient = useQueryClient();

  function refresh(listingId?: string) {
    void queryClient.invalidateQueries({ queryKey: ['listings'] });
    void queryClient.invalidateQueries({ queryKey: ['my-listings'] });
    // Chats show whether their listing is still open.
    void queryClient.invalidateQueries({ queryKey: ['chats'] });
    if (listingId) {
      void queryClient.invalidateQueries({ queryKey: ['listing', listingId] });
    }
  }

  return {
    create: useMutation({ mutationFn: (input: ListingInput) => createListing(input), onSuccess: () => refresh() }),
    update: useMutation({
      mutationFn: ({ id, input }: { id: string; input: ListingInput }) => updateListing(id, input),
      onSuccess: (_listing, { id }) => refresh(id),
    }),
    sold: useMutation({ mutationFn: (id: string) => markSold(id), onSuccess: (_listing, id) => refresh(id) }),
    relist: useMutation({ mutationFn: (id: string) => relist(id), onSuccess: (_listing, id) => refresh(id) }),
    remove: useMutation({ mutationFn: (id: string) => removeListing(id), onSuccess: (_none, id) => refresh(id) }),
  };
}
