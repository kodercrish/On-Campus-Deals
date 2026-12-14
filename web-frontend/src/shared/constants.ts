import type { Category, Condition, SortKey } from './types';

// Fixed lists in v1. The backend has the same ones as enums; if they change, both change together.

export const CATEGORIES: { value: Category; label: string }[] = [
  { value: 'BOOKS', label: 'Books' },
  { value: 'ELECTRONICS', label: 'Electronics' },
  { value: 'FURNITURE', label: 'Furniture' },
  { value: 'CYCLES', label: 'Cycles' },
  { value: 'CLOTHING', label: 'Clothing' },
  { value: 'SPORTS', label: 'Sports' },
  { value: 'STATIONERY', label: 'Stationery' },
  { value: 'OTHER', label: 'Other' },
];

export const CATEGORY_EMOJI: Record<Category, string> = {
  BOOKS: '📚',
  ELECTRONICS: '💻',
  FURNITURE: '🪑',
  CYCLES: '🚲',
  CLOTHING: '👕',
  SPORTS: '🏏',
  STATIONERY: '✏️',
  OTHER: '📦',
};

export const CONDITIONS: { value: Condition; label: string }[] = [
  { value: 'NEW', label: 'New' },
  { value: 'LIKE_NEW', label: 'Like new' },
  { value: 'USED', label: 'Used' },
];

export const SORTS: { value: SortKey; label: string }[] = [
  { value: 'newest', label: 'Newest first' },
  { value: 'price_asc', label: 'Price: low to high' },
  { value: 'price_desc', label: 'Price: high to low' },
];

export function categoryLabel(value: Category): string {
  return CATEGORIES.find((c) => c.value === value)?.label ?? value;
}

export function conditionLabel(value: Condition): string {
  return CONDITIONS.find((c) => c.value === value)?.label ?? value;
}

export const MAX_MESSAGE_LENGTH = 2000;
