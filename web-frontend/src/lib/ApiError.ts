/** An error answer from the backend. They all have the same JSON shape. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  /** Shown to the user so they can quote it; it finds the request in the logs. */
  readonly requestId: string | null;

  constructor(status: number, code: string, message: string, requestId: string | null = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.requestId = requestId;
  }
}

// Messages for the errors people can actually run into. Anything else falls back to the status.
const MESSAGES: Record<string, string> = {
  LISTING_NOT_FOUND: 'This listing is no longer available.',
  CHAT_CLOSED: 'This listing is no longer available, so you can no longer send messages.',
  LISTING_UNAVAILABLE: 'This listing is no longer available.',
  OWN_LISTING: 'You cannot start a chat on your own listing.',
  NOT_OWNER: 'Only the owner of the listing can do that.',
  NOT_PARTICIPANT: 'This is not your chat.',
  MEDIA_LIMIT_REACHED: 'You have reached the limit of files for this listing.',
  STORAGE_UNAVAILABLE: 'File storage is busy. Please try again.',
  BAD_CREDENTIALS: 'Wrong email or password.',
};

/** Text that is safe and helpful to show for any error. */
export function friendlyMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const known = MESSAGES[error.code];
    if (known) return known;
    if (error.status === 404) return 'We could not find that.';
    if (error.status === 409 || error.status === 400 || error.status === 422) return error.message;
    if (error.status === 401) return 'Please sign in again.';
    if (error.status === 403) return 'You are not allowed to do that.';
    if (error.status >= 500) return 'The service is busy. Please try again in a moment.';
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return 'Something went wrong.';
}
