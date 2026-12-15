import { useQuery, useQueryClient } from '@tanstack/react-query';
import { createContext, useCallback, useContext, useEffect, useMemo, type ReactNode } from 'react';
import { setUnauthorizedHandler } from '../../lib/httpClient';
import type { User } from '../../shared/types';
import { fetchMe, logout as logoutRequest } from './authApi';

type AuthState =
  | { status: 'loading' }
  | { status: 'error'; error: unknown; retry: () => void }
  | { status: 'out' }
  | { status: 'in'; user: User };

type AuthContextValue = AuthState & { logout: () => Promise<void> };

const AuthContext = createContext<AuthContextValue | null>(null);

export const ME_KEY = ['me'];

/** Asks "who am I?" once when the app starts and shares the answer with every page. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const me = useQuery({ queryKey: ME_KEY, queryFn: fetchMe, retry: false, staleTime: Infinity });

  // If the session ends while the app is open, any request answered with 401 lands here.
  useEffect(() => {
    setUnauthorizedHandler(() => queryClient.setQueryData(ME_KEY, null));
    return () => setUnauthorizedHandler(undefined);
  }, [queryClient]);

  const logout = useCallback(async () => {
    try {
      await logoutRequest();
    } finally {
      // Forget everything except the sign-in state itself, so the next person on this browser
      // cannot see old data. (clear() would also detach the observer that watches ME_KEY.)
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== ME_KEY[0] });
      queryClient.setQueryData(ME_KEY, null);
    }
  }, [queryClient]);

  const value = useMemo<AuthContextValue>(() => {
    if (me.isError) return { status: 'error', error: me.error, retry: () => void me.refetch(), logout };
    if (me.isPending) return { status: 'loading', logout };
    if (me.data) return { status: 'in', user: me.data, logout };
    return { status: 'out', logout };
  }, [me, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}

/** For pages behind the sign-in guard, where the user is always there. */
export function useCurrentUser(): User {
  const auth = useAuth();
  if (auth.status !== 'in') {
    throw new Error('useCurrentUser used outside a signed-in page');
  }
  return auth.user;
}
