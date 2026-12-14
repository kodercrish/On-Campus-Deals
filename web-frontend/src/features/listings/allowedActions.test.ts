import { describe, expect, it } from 'vitest';
import { allowedActions } from './allowedActions';

describe('allowedActions', () => {
  it('lets the owner edit, sell or remove an active listing', () => {
    expect(allowedActions('ACTIVE')).toEqual(['edit', 'sold', 'remove']);
  });

  it('lets the owner relist or remove a sold listing, but not edit it', () => {
    expect(allowedActions('SOLD')).toEqual(['relist', 'remove']);
  });

  it('offers nothing for a removed listing', () => {
    expect(allowedActions('REMOVED')).toEqual([]);
  });
});
