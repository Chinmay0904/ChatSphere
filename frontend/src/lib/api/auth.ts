import { api } from '@/lib/api/client';
import type { AuthUser, DirectoryUser } from '@/types';

export interface LoginPayload {
  identifier: string;
  password: string;
}

export interface RegisterPayload {
  displayName: string;
  username: string;
  email: string;
  password: string;
}

export interface UpdateProfilePayload {
  displayName: string;
  username: string;
  bio: string;
  avatarUrl: string;
}

/** Current session, or a 401 when nobody is signed in. */
export function fetchCurrentUser(signal?: AbortSignal): Promise<AuthUser> {
  return api.get<AuthUser>('/users/me', signal);
}

export function loginRequest(payload: LoginPayload): Promise<AuthUser> {
  return api.post<AuthUser>('/auth/login', payload);
}

export function registerRequest(payload: RegisterPayload): Promise<AuthUser> {
  return api.post<AuthUser>('/auth/register', payload);
}

export async function logoutRequest(): Promise<void> {
  await api.post<void>('/auth/logout');
}

export function updateProfileRequest(payload: UpdateProfilePayload): Promise<AuthUser> {
  return api.put<AuthUser>('/users/me', payload);
}

export function searchUsers(query: string, signal?: AbortSignal): Promise<DirectoryUser[]> {
  return api.get<DirectoryUser[]>(`/users/search?q=${encodeURIComponent(query)}`, signal);
}
