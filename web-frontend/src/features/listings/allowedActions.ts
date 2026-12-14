import type { ListingStatus } from '../../shared/types';

export type ListingAction = 'edit' | 'sold' | 'relist' | 'remove';

/**
 * Which buttons the owner sees. This copies the server's status rules (ListingStatus.canMoveTo),
 * but only to hide buttons that would not work: a forced request still gets a 409 from the server.
 */
export function allowedActions(status: ListingStatus): ListingAction[] {
  switch (status) {
    case 'ACTIVE':
      return ['edit', 'sold', 'remove'];
    case 'SOLD':
      return ['relist', 'remove'];
    case 'REMOVED':
      return [];
  }
}
