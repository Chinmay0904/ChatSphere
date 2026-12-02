import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api/client';
import type { HealthResponse } from '@/types';

export const healthQueryKey = ['system', 'health'] as const;

async function fetchHealth(signal?: AbortSignal): Promise<HealthResponse> {
  return api.get<HealthResponse>('/health', signal);
}

/**
 * Live backend probe. Renders as a subtle status dot — a failed probe is an expected
 * state (backend not running), not a user-facing error.
 */
export function useHealth() {
  return useQuery({
    queryKey: healthQueryKey,
    queryFn: ({ signal }) => fetchHealth(signal),
    refetchInterval: 30_000,
    retry: 1,
    staleTime: 15_000,
  });
}
