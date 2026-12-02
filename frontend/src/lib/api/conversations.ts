import { api } from '@/lib/api/client';
import type { ChatMessage, Conversation, MessagePage } from '@/types';

export function fetchConversations(signal?: AbortSignal): Promise<Conversation[]> {
  return api.get<Conversation[]>('/conversations', signal);
}

export function fetchConversation(id: string, signal?: AbortSignal): Promise<Conversation> {
  return api.get<Conversation>(`/conversations/${encodeURIComponent(id)}`, signal);
}

/** Idempotent server-side: the same two users always resolve to one direct thread. */
export function createDirectConversation(userId: string): Promise<Conversation> {
  return api.post<Conversation>('/conversations/direct', { userId });
}

export function fetchMessages(
  conversationId: string,
  beforeSeq?: number,
  signal?: AbortSignal,
): Promise<MessagePage> {
  const params = new URLSearchParams({ limit: '50' });
  if (beforeSeq !== undefined) params.set('beforeSeq', String(beforeSeq));

  return api.get<MessagePage>(
    `/conversations/${encodeURIComponent(conversationId)}/messages?${params.toString()}`,
    signal,
  );
}

export interface SendMessagePayload {
  clientMessageId: string;
  type: 'TEXT';
  content: string;
}

/** Retry with the same clientMessageId; the backend returns the stored row instead of duplicating. */
export function sendMessageRequest(
  conversationId: string,
  payload: SendMessagePayload,
): Promise<ChatMessage> {
  return api.post<ChatMessage>(
    `/conversations/${encodeURIComponent(conversationId)}/messages`,
    payload,
  );
}

export async function markConversationRead(conversationId: string): Promise<void> {
  await api.post<void>(`/conversations/${encodeURIComponent(conversationId)}/read`);
}

export function editMessageRequest(
  conversationId: string,
  messageId: string,
  content: string,
): Promise<ChatMessage> {
  return api.patch<ChatMessage>(
    `/conversations/${encodeURIComponent(conversationId)}/messages?messageId=${encodeURIComponent(messageId)}&content=${encodeURIComponent(content)}`,
  );
}

export function deleteMessageRequest(
  conversationId: string,
  messageId: string,
): Promise<void> {
  return api.delete<void>(`/conversations/${encodeURIComponent(conversationId)}/messages?messageId=${encodeURIComponent(messageId)}`);
}

export function searchMessagesRequest(
  conversationId: string,
  query: string,
  beforeSeq?: number,
  limit?: number,
): Promise<MessagePage> {
  const params = new URLSearchParams();
  params.set('query', query);
  if (beforeSeq !== undefined) params.set('beforeSeq', String(beforeSeq));
  if (limit !== undefined) params.set('limit', String(limit));

  return api.get<MessagePage>(
    `/conversations/${encodeURIComponent(conversationId)}/messages/search?${params.toString()}`,
  );
}

export function pinConversationRequest(
  conversationId: string,
  pinned: boolean,
): Promise<void> {
  return api.patch<void>(`/conversations/${encodeURIComponent(conversationId)}/pin?pinned=${pinned}`);
}

export function archiveConversationRequest(
  conversationId: string,
  archived: boolean,
): Promise<void> {
  return api.patch<void>(`/conversations/${encodeURIComponent(conversationId)}/archive?archived=${archived}`);
}

export function muteConversationRequest(
  conversationId: string,
  muted: boolean,
): Promise<void> {
  return api.patch<void>(`/conversations/${encodeURIComponent(conversationId)}/mute?muted=${muted}`);
}