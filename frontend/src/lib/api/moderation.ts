import { api } from '@/lib/api/client';

export interface CreatedReport {
  id: string;
  messageId: string;
  reviewStatus: string;
  createdAt: string;
}

export function blockUserRequest(userId: string): Promise<void> {
  return api.post<void>('/blocks', { blockedUserId: userId });
}

export function unblockUserRequest(userId: string): Promise<void> {
  return api.delete<void>(`/blocks/${encodeURIComponent(userId)}`);
}

export function fetchBlockedUsers(signal?: AbortSignal): Promise<string[]> {
  return api.get<string[]>('/blocks/blocked', signal);
}

export function reportMessageRequest(messageId: string, reason: string): Promise<CreatedReport> {
  return api.post<CreatedReport>('/reports', { messageId, reason });
}
