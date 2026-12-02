import { create } from 'zustand';
import { ApiError } from '@/lib/api/client';
import {
  fetchCurrentUser,
  loginRequest,
  logoutRequest,
  registerRequest,
  updateProfileRequest,
  type LoginPayload,
  type RegisterPayload,
  type UpdateProfilePayload,
} from '@/lib/api/auth';
import type { AuthUser } from '@/types';

/**
 * Explicit authentication states. The UI never infers "signed in" from a cached value —
 * AUTHENTICATED is only set after the server confirms the session.
 */
export type AuthStatus =
  | 'LOGGED_OUT'
  | 'AUTHENTICATING'
  | 'AUTHENTICATED'
  | 'INVALID_CREDENTIALS'
  | 'SESSION_EXPIRED'
  | 'REGISTRATION_PENDING'
  | 'REGISTRATION_FAILED'
  | 'ACCOUNT_SUSPENDED';

export interface AuthFailure {
  message: string;
  fieldErrors: Record<string, string>;
}

interface AuthState {
  status: AuthStatus;
  user: AuthUser | null;
  error: AuthFailure | null;
  initialized: boolean;
  bootstrap: () => Promise<void>;
  login: (payload: LoginPayload) => Promise<boolean>;
  register: (payload: RegisterPayload) => Promise<boolean>;
  logout: () => Promise<void>;
  updateProfile: (payload: UpdateProfilePayload) => Promise<boolean>;
  markSessionExpired: () => void;
  clearError: () => void;
}

function toFailure(error: unknown): AuthFailure {
  if (error instanceof ApiError) {
    return { message: error.detail, fieldErrors: error.fieldErrors };
  }
  return {
    message: 'Something went wrong. Check your connection and try again.',
    fieldErrors: {},
  };
}

export const useAuthStore = create<AuthState>((set, get) => ({
  // The very first render must not assume a session either way.
  status: 'AUTHENTICATING',
  user: null,
  error: null,
  initialized: false,

  bootstrap: async () => {
    if (get().initialized) return;
    set({ initialized: true, status: 'AUTHENTICATING' });

    try {
      const user = await fetchCurrentUser();
      set({ user, status: 'AUTHENTICATED', error: null });
    } catch (error) {
      const expired = error instanceof ApiError && error.status === 401;
      set({ user: null, status: 'LOGGED_OUT', error: expired ? null : toFailure(error) });
    }
  },

  login: async (payload) => {
    set({ status: 'AUTHENTICATING', error: null });

    try {
      const user = await loginRequest(payload);
      set({ user, status: 'AUTHENTICATED', error: null });
      return true;
    } catch (error) {
      const failure = toFailure(error);

      if (error instanceof ApiError && error.isSuspended) {
        set({ status: 'ACCOUNT_SUSPENDED', user: null, error: failure });
      } else if (error instanceof ApiError && error.status === 401) {
        set({ status: 'INVALID_CREDENTIALS', user: null, error: failure });
      } else {
        set({ status: 'LOGGED_OUT', user: null, error: failure });
      }

      return false;
    }
  },

  register: async (payload) => {
    set({ status: 'REGISTRATION_PENDING', error: null });

    try {
      const user = await registerRequest(payload);
      set({ user, status: 'AUTHENTICATED', error: null });
      return true;
    } catch (error) {
      set({ status: 'REGISTRATION_FAILED', user: null, error: toFailure(error) });
      return false;
    }
  },

  logout: async () => {
    try {
      await logoutRequest();
    } catch {
      // A failed logout still clears local state; the cookie is HttpOnly and short-lived.
    } finally {
      set({ user: null, status: 'LOGGED_OUT', error: null });
    }
  },

  updateProfile: async (payload) => {
    try {
      const user = await updateProfileRequest(payload);
      set({ user, status: 'AUTHENTICATED', error: null });
      return true;
    } catch (error) {
      const failure = toFailure(error);

      if (error instanceof ApiError && error.status === 401) {
        set({ user: null, status: 'SESSION_EXPIRED', error: failure });
      } else {
        set({ error: failure });
      }

      return false;
    }
  },

  markSessionExpired: () => set({ user: null, status: 'SESSION_EXPIRED' }),

  clearError: () => set({ error: null }),
}));
