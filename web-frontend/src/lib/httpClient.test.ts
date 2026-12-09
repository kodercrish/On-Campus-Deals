import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './ApiError';
import { http, setUnauthorizedHandler } from './httpClient';

function reply(status: number, body?: unknown, headers: Record<string, string> = {}) {
  return new Response(body === undefined ? null : JSON.stringify(body), { status, headers });
}

describe('httpClient', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    fetchMock.mockReset();
    setUnauthorizedHandler(undefined);
    vi.unstubAllGlobals();
  });

  it('sends the cookie along and reads the JSON answer', async () => {
    fetchMock.mockResolvedValue(reply(200, { hello: 'world' }));

    const result = await http.get<{ hello: string }>('/api/things');

    expect(result).toEqual({ hello: 'world' });
    expect(fetchMock).toHaveBeenCalledWith('/api/things', expect.objectContaining({
      method: 'GET',
      credentials: 'same-origin',
    }));
  });

  it('sends a JSON body with the right header', async () => {
    fetchMock.mockResolvedValue(reply(201, { id: '1' }));

    await http.post('/api/listings', { title: 'Lamp' });

    const [, init] = fetchMock.mock.calls[0];
    expect(init.method).toBe('POST');
    expect(init.headers).toEqual({ 'Content-Type': 'application/json' });
    expect(init.body).toBe('{"title":"Lamp"}');
  });

  it('sends no body or content type when there is none', async () => {
    fetchMock.mockResolvedValue(reply(200, {}));

    await http.post('/api/listings/1/sold');

    const [, init] = fetchMock.mock.calls[0];
    expect(init.body).toBeUndefined();
    expect(init.headers).toBeUndefined();
  });

  it('answers undefined for 204 No Content', async () => {
    fetchMock.mockResolvedValue(reply(204));

    expect(await http.delete('/api/listings/1')).toBeUndefined();
  });

  it('turns the backend error shape into an ApiError', async () => {
    fetchMock.mockResolvedValue(
      reply(409, { status: 409, code: 'CHAT_CLOSED', message: 'closed', requestId: 'req-1' }),
    );

    const error = await http.post('/api/chats/1/messages', {}).catch((e) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 409, code: 'CHAT_CLOSED', message: 'closed', requestId: 'req-1' });
  });

  it('copes with an error that is not JSON', async () => {
    fetchMock.mockResolvedValue(new Response('<html>bad gateway</html>', {
      status: 502,
      statusText: 'Bad Gateway',
      headers: { 'X-Request-Id': 'req-9' },
    }));

    const error = await http.get('/api/things').catch((e) => e);

    expect(error).toMatchObject({ status: 502, code: 'UNKNOWN', message: 'Bad Gateway', requestId: 'req-9' });
  });

  it('tells the unauthorized handler about a 401', async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    fetchMock.mockResolvedValue(reply(401, { status: 401, code: 'UNAUTHENTICATED', message: 'Please sign in' }));

    await expect(http.get('/api/listings')).rejects.toMatchObject({ status: 401 });

    expect(handler).toHaveBeenCalledTimes(1);
  });

  it('does not treat a 401 as a logout when asked to stay quiet', async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    fetchMock.mockResolvedValue(reply(401, { status: 401, code: 'UNAUTHENTICATED', message: 'Please sign in' }));

    await expect(http.get('/api/auth/me', { quiet401: true })).rejects.toMatchObject({ status: 401 });

    expect(handler).not.toHaveBeenCalled();
  });

  it('does not call the handler for other errors', async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    fetchMock.mockResolvedValue(reply(403, { status: 403, code: 'NOT_OWNER', message: 'no' }));

    await expect(http.get('/api/listings/1')).rejects.toMatchObject({ status: 403 });

    expect(handler).not.toHaveBeenCalled();
  });
});
