import { describe, expect, it } from 'vitest';
import { ApiError, friendlyMessage } from './ApiError';

describe('friendlyMessage', () => {
  it('uses a plain sentence for errors people run into', () => {
    expect(friendlyMessage(new ApiError(409, 'CHAT_CLOSED', 'x'))).toContain('no longer available');
    expect(friendlyMessage(new ApiError(404, 'LISTING_NOT_FOUND', 'x'))).toBe('This listing is no longer available.');
    expect(friendlyMessage(new ApiError(403, 'NOT_OWNER', 'x'))).toContain('owner');
  });

  it('shows the server message for rule violations it has no special text for', () => {
    expect(friendlyMessage(new ApiError(409, 'SOMETHING_NEW', 'A SOLD listing cannot become SOLD'))).toBe(
      'A SOLD listing cannot become SOLD',
    );
    expect(friendlyMessage(new ApiError(400, 'VALIDATION_FAILED', 'title: must not be blank'))).toBe(
      'title: must not be blank',
    );
  });

  it('says the service is busy for server errors', () => {
    expect(friendlyMessage(new ApiError(503, 'SERVICE_UNAVAILABLE', 'x'))).toContain('busy');
    expect(friendlyMessage(new ApiError(500, 'INTERNAL_ERROR', 'x'))).toContain('busy');
  });

  it('copes with errors that are not ApiErrors', () => {
    expect(friendlyMessage(new Error('Network down'))).toBe('Network down');
    expect(friendlyMessage('weird')).toBe('Something went wrong.');
  });
});
