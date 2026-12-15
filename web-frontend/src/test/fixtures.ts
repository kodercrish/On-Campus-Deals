import type { ChatView, ListingCard, ListingDetails, MessageView, User } from '../shared/types';

// Sample data for tests.

export const asha: User = { userId: 'user-asha', name: 'Asha', email: 'asha@campus.edu', role: 'student' };
export const ben: User = { userId: 'user-ben', name: 'Ben', email: 'ben@campus.edu', role: 'student' };

export function listingCard(overrides: Partial<ListingCard> = {}): ListingCard {
  return {
    id: 'listing-1',
    title: 'Physics book',
    price: 450,
    category: 'BOOKS',
    condition: 'USED',
    status: 'ACTIVE',
    thumbnailUrl: null,
    ownerId: ben.userId,
    ownerName: ben.name,
    createdAt: '2026-01-01T10:00:00Z',
    ...overrides,
  };
}

export function listingDetails(overrides: Partial<ListingDetails> = {}): ListingDetails {
  return {
    id: 'listing-1',
    title: 'Physics book',
    description: 'Second edition, no markings.',
    price: 450,
    category: 'BOOKS',
    condition: 'USED',
    status: 'ACTIVE',
    owner: { userId: ben.userId, name: ben.name },
    media: [],
    createdAt: '2026-01-01T10:00:00Z',
    updatedAt: '2026-01-01T10:00:00Z',
    ...overrides,
  };
}

export function chatView(overrides: Partial<ChatView> = {}): ChatView {
  return {
    id: 'chat-1',
    listing: { id: 'listing-1', title: 'Physics book', thumbnailUrl: null, status: 'ACTIVE' },
    otherUser: { userId: ben.userId, name: ben.name },
    lastMessagePreview: 'Is it available?',
    lastMessageAt: '2026-01-01T10:05:00Z',
    canSend: true,
    unreadCount: 0,
    ...overrides,
  };
}

export function message(overrides: Partial<MessageView> = {}): MessageView {
  return {
    id: 'message-1',
    senderId: asha.userId,
    text: 'Is it available?',
    createdAt: '2026-01-01T10:05:00Z',
    ...overrides,
  };
}
