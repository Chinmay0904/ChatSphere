import { api } from '@/lib/api/client';
import type { MessageReaction } from '@/types';

export function fetchConversationReactions(
  conversationId: string,
  signal?: AbortSignal,
): Promise<MessageReaction[]> {
  return api.get<MessageReaction[]>(
    `/reactions/conversation/${encodeURIComponent(conversationId)}`,
    signal,
  );
}

export function addReactionRequest(messageId: string, emoji: string): Promise<MessageReaction> {
  return api.post<MessageReaction>('/reactions', { messageId, emoji });
}

export function removeReactionRequest(messageId: string, emoji: string): Promise<void> {
  return api.patch<void>(`/reactions/remove/${encodeURIComponent(messageId)}`, { emoji });
}
