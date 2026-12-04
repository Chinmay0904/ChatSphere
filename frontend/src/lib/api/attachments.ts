import { api } from '@/lib/api/client';
import type { MessageAttachment } from '@/types';

export function fetchConversationAttachments(
  conversationId: string,
  signal?: AbortSignal,
): Promise<MessageAttachment[]> {
  return api.get<MessageAttachment[]>(
    `/attachments/conversation/${encodeURIComponent(conversationId)}`,
    signal,
  );
}

/** Uploads against an already-persisted message, because storage keys the message id. */
export function uploadAttachment(
  messageId: string,
  file: File,
  durationMs?: number,
): Promise<MessageAttachment> {
  const params = new URLSearchParams({ messageId });
  if (durationMs !== undefined) params.set('durationMs', String(Math.round(durationMs)));

  const form = new FormData();
  form.append('file', file);

  return api.postForm<MessageAttachment>(`/attachments/upload?${params.toString()}`, form);
}

export function deleteAttachmentRequest(attachmentId: string): Promise<void> {
  return api.patch<void>(`/attachments/delete/${encodeURIComponent(attachmentId)}`);
}
