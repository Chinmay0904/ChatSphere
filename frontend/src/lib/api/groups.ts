import { api } from '@/lib/api/client';
import type { Conversation, ConversationMember } from '@/types';

export interface CreateGroupPayload {
  title: string;
  description?: string;
  avatarUrl?: string;
  memberIds: string[];
}

export interface UpdateGroupPayload {
  title: string;
  description?: string;
  avatarUrl?: string;
}

export function createGroupRequest(payload: CreateGroupPayload): Promise<Conversation> {
  return api.post<Conversation>('/conversations/groups', payload);
}

export function updateGroupRequest(
  conversationId: string,
  payload: UpdateGroupPayload,
): Promise<Conversation> {
  return api.put<Conversation>(`/conversations/${encodeURIComponent(conversationId)}`, payload);
}

export function addGroupMembersRequest(
  conversationId: string,
  userIds: string[],
): Promise<Conversation> {
  return api.post<Conversation>(
    `/conversations/${encodeURIComponent(conversationId)}/members`,
    { userIds },
  );
}

export async function removeGroupMemberRequest(
  conversationId: string,
  userId: string,
): Promise<void> {
  await api.delete<void>(
    `/conversations/${encodeURIComponent(conversationId)}/members/${encodeURIComponent(userId)}`,
  );
}

export async function updateGroupMemberRoleRequest(
  conversationId: string,
  userId: string,
  role: 'ADMIN' | 'MEMBER',
): Promise<void> {
  await api.put<void>(
    `/conversations/${encodeURIComponent(conversationId)}/members/${encodeURIComponent(userId)}/role`,
    { role },
  );
}

export async function leaveGroupRequest(conversationId: string): Promise<void> {
  await api.post<void>(`/conversations/${encodeURIComponent(conversationId)}/leave`);
}

export function fetchGroupMembers(
  conversationId: string,
  signal?: AbortSignal,
): Promise<ConversationMember[]> {
  return api.get<ConversationMember[]>(
    `/conversations/${encodeURIComponent(conversationId)}/members`,
    signal,
  );
}
