import { create } from 'zustand';

interface UiState {
  activeConversationId: string | null;
  detailsOpen: boolean;
  theme: 'dark' | 'light';
  setActiveConversation: (id: string) => void;
  clearActiveConversation: () => void;
  setDetailsOpen: (open: boolean) => void;
  toggleDetails: () => void;
  setTheme: (theme: 'dark' | 'light') => void;
  toggleTheme: () => void;
}

/**
 * Ephemeral UI state only. Server data belongs in TanStack Query (Phase 3);
 * nothing here is persisted or treated as authoritative.
 */
export const useUiStore = create<UiState>((set) => ({
  activeConversationId: null,
  detailsOpen: false,
  theme: (localStorage.getItem('theme') as 'dark' | 'light') || 'dark',
  setActiveConversation: (id) => set({ activeConversationId: id, detailsOpen: false }),
  clearActiveConversation: () => set({ activeConversationId: null, detailsOpen: false }),
  setDetailsOpen: (open) => set({ detailsOpen: open }),
  toggleDetails: () => set((state) => ({ detailsOpen: !state.detailsOpen })),
  setTheme: (theme) => {
    localStorage.setItem('theme', theme);
    document.documentElement.classList.toggle('dark', theme === 'dark');
    set({ theme });
  },
  toggleTheme: () => {
    set((state) => {
      const newTheme = state.theme === 'dark' ? 'light' : 'dark';
      localStorage.setItem('theme', newTheme);
      document.documentElement.classList.toggle('dark', newTheme === 'dark');
      return { theme: newTheme };
    });
  },
}));