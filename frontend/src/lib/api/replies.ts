import { api } from '@/lib/api/client';
import type { MessageReply } from '@/types';

export function fetchConversationReplies(
  conversationId: string,
  signal?: AbortSignal,
): Promise<MessageReply[]> {
  return api.get<MessageReply[]>(
    `/replies/conversation/${encodeURIComponent(conversationId)}`,
    signal,
  );
}

export function createReplyRequest(
  messageId: string,
  originalMessageId: string,
): Promise<MessageReply> {
  return api.post<MessageReply>('/replies', { messageId, originalMessageId, content: '' });
}
