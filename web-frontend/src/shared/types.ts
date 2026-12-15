// The shapes the backend sends and receives. They mirror the DTOs of the services.

export type Category =
  | 'BOOKS'
  | 'ELECTRONICS'
  | 'FURNITURE'
  | 'CYCLES'
  | 'CLOTHING'
  | 'SPORTS'
  | 'STATIONERY'
  | 'OTHER';

export type Condition = 'NEW' | 'LIKE_NEW' | 'USED';

export type ListingStatus = 'ACTIVE' | 'SOLD' | 'REMOVED';

export type MediaType = 'IMAGE' | 'VIDEO';

export interface User {
  userId: string;
  name: string;
  email: string;
  role: string;
}

export interface ProviderInfo {
  provider: string;
  buttonLabel: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

// ---- listings ----

/** How a price compares with what the model thinks the item is worth. */
export type DealRating = 'GREAT' | 'FAIR' | 'HIGH';

export interface Deal {
  rating: DealRating;
  fairPrice: number;
}

export interface ListingCard {
  id: string;
  title: string;
  price: number;
  category: Category;
  condition: Condition;
  status: ListingStatus;
  thumbnailUrl: string | null;
  ownerId: string;
  ownerName: string;
  createdAt: string;
  /** Missing when the advice service has no opinion. */
  deal?: Deal | null;
}

/** The ML service's view of one listing: is the price fair, and what else is like it. */
export interface ListingInsights {
  deal: Deal | null;
  similar: ListingCard[];
}

export interface MediaView {
  id: string;
  type: MediaType;
  url: string;
  position: number;
}

export interface ListingDetails {
  id: string;
  title: string;
  description: string;
  price: number;
  category: Category;
  condition: Condition;
  status: ListingStatus;
  owner: { userId: string; name: string };
  media: MediaView[];
  createdAt: string;
  updatedAt: string;
}

/** What the sell/edit form sends. */
export interface ListingInput {
  title: string;
  description: string;
  price: number;
  category: Category;
  condition: Condition;
}

export interface ListingResponse extends ListingInput {
  id: string;
  ownerId: string;
  status: ListingStatus;
  createdAt: string;
  updatedAt: string;
}

/** What the sell form asks the price hint about. */
export type PriceSuggestionInput = Pick<ListingInput, 'title' | 'description' | 'category' | 'condition'>;

/** available is false when there is no hint (the advice service is off or down). */
export interface PriceSuggestion {
  available: boolean;
  suggestedPrice: number | null;
  low: number | null;
  high: number | null;
}

/** The model's guess at a category. available is false when there is no guess. */
export interface CategorySuggestion {
  available: boolean;
  category: Category | null;
  confidence: number | null;
}

export interface UploadPermit {
  mediaId: string;
  uploadUrl: string;
  method: string;
  expiresInSeconds: number;
}

export interface SearchCriteria {
  q: string;
  category: Category | '';
  condition: Condition | '';
  minPrice: string;
  maxPrice: string;
  sort: SortKey;
  page: number;
}

export type SortKey = 'newest' | 'price_asc' | 'price_desc';

// ---- chat ----

export interface ChatView {
  id: string;
  listing: { id: string; title: string; thumbnailUrl: string | null; status: ListingStatus };
  otherUser: { userId: string; name: string };
  lastMessagePreview: string | null;
  lastMessageAt: string | null;
  canSend: boolean;
  /** Messages from the other person not seen yet. */
  unreadCount: number;
}

export interface MessageView {
  id: string;
  senderId: string;
  text: string;
  createdAt: string;
}

/** A message in the chat window. While it is being sent it only exists in this browser. */
export interface ChatMessage extends MessageView {
  clientMessageId?: string;
  state: 'sent' | 'sending' | 'failed';
  errorCode?: string;
}

/** Frames the server sends over the socket. */
export type ServerFrame =
  | { type: 'MESSAGE'; chatId: string; message: MessageView; clientMessageId: string | null }
  | { type: 'ERROR'; code: string; message: string; clientMessageId: string | null };

export interface SendFrame {
  type: 'SEND';
  chatId: string;
  clientMessageId: string;
  text: string;
}
