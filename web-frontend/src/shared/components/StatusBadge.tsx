import type { ListingStatus } from '../types';

const LABELS: Record<ListingStatus, string> = {
  ACTIVE: 'Available',
  SOLD: 'Sold',
  REMOVED: 'Removed',
};

export function StatusBadge({ status }: { status: ListingStatus }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{LABELS[status]}</span>;
}
