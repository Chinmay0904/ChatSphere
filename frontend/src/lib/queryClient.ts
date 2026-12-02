import { QueryClient } from '@tanstack/react-query';

/** Single client shared by providers, chat mutations and cache invalidation. */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});
