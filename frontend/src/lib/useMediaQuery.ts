import { useSyncExternalStore } from 'react';

/**
 * SSR-safe media query hook. `useSyncExternalStore` subscribes to the browser
 * media query directly, so changing the query string re-reads the correct state
 * without a state-synchronising effect.
 */
export function useMediaQuery(query: string): boolean {
  return useSyncExternalStore(
    (onChange) => {
      const media = window.matchMedia(query);
      media.addEventListener('change', onChange);
      return () => media.removeEventListener('change', onChange);
    },
    () => (typeof window === 'undefined' ? false : window.matchMedia(query).matches),
    () => false,
  );
}
