import { ApiError } from '../../lib/ApiError';
import { http } from '../../lib/httpClient';
import type { ProviderInfo, User } from '../../shared/types';

/** The signed-in user, or null if nobody is signed in. */
export async function fetchMe(): Promise<User | null> {
  try {
    return await http.get<User>('/api/auth/me', { quiet401: true });
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null;
    }
    throw error;
  }
}

/** Which login the backend uses, and what its button should say. */
export function fetchProviderInfo(): Promise<ProviderInfo> {
  return http.get<ProviderInfo>('/api/auth/config');
}

/** Email and password sign-in. The answer sets the session cookie. */
export function signIn(email: string, password: string): Promise<User> {
  return http.post<User>('/api/auth/signin', { email, password }, { quiet401: true });
}

export function register(name: string, email: string, password: string): Promise<User> {
  return http.post<User>('/api/auth/register', { name, email, password });
}

export function logout(): Promise<void> {
  return http.post<void>('/api/auth/logout');
}
