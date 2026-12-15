import { ApiError } from './ApiError';

/**
 * Every call to the backend goes through here (nothing else uses fetch). Paths are relative:
 * the gateway serves both the page and the API, so there is no CORS and no URL to configure.
 * The session cookie is HttpOnly, so JavaScript never sees the token; it is just sent along.
 */

let onUnauthorized: (() => void) | undefined;

/** Called when any request is answered with 401 (the session ended). */
export function setUnauthorizedHandler(handler: (() => void) | undefined): void {
  onUnauthorized = handler;
}

interface RequestOptions {
  /** For "who am I?" and signing in: a 401 there is an answer, not a reason to log out. */
  quiet401?: boolean;
}

async function request<T>(method: string, path: string, body?: unknown, options: RequestOptions = {}): Promise<T> {
  const response = await fetch(path, {
    method,
    credentials: 'same-origin',
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  if (response.ok) {
    return (response.status === 204 ? undefined : await response.json()) as T;
  }

  const error = await toApiError(response);
  if (response.status === 401 && !options.quiet401) {
    onUnauthorized?.();
  }
  throw error;
}

async function toApiError(response: Response): Promise<ApiError> {
  const requestId = response.headers.get('X-Request-Id');
  try {
    const body = await response.json();
    return new ApiError(
      body.status ?? response.status,
      body.code ?? 'UNKNOWN',
      body.message ?? response.statusText,
      body.requestId ?? requestId,
    );
  } catch {
    return new ApiError(response.status, 'UNKNOWN', response.statusText || 'Request failed', requestId);
  }
}

export const http = {
  get: <T>(path: string, options?: RequestOptions) => request<T>('GET', path, undefined, options),
  post: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('POST', path, body, options),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body),
  delete: <T>(path: string) => request<T>('DELETE', path),
};
