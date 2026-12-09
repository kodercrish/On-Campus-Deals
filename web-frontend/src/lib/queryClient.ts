import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './ApiError';

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 15_000,
        refetchOnWindowFocus: false,
        // A 4xx answer will not change by asking again; only retry when the service is struggling.
        retry: (failures, error) => !(error instanceof ApiError && error.status < 500) && failures < 2,
      },
    },
  });
}

export const queryClient = createQueryClient();
