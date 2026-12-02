import { create } from 'zustand';
import type { ChatMessage } from '@/types';
import {
  deleteMessageRequest,
  editMessageRequest,
  searchMessagesRequest,
  sendMessageRequest,
} from '@/lib/api/conversations';
import { queryClient } from '@/lib/queryClient';

interface ChatState {
  /** Optimistic messages per conversation, kept until the server confirms or the send fails. */
  outbox: Record<string, ChatMessage[]>;
  send: (conversationId: string, content: string) => Promise<void>;
  retry: (conversationId: string, message: ChatMessage) => Promise<void>;
  confirm: (clientMessageId: string | null) => void;
  /** Per-conversation edit/delete/search state */
  editingMessage: string | null;
  deletingMessage: string | null;
  searching: boolean;
  searchQuery: string;
  searchResults: ChatMessage[];
  /** Actions */
  editMessage: (conversationId: string, messageId: string, content: string) => Promise<void>;
  deleteMessage: (conversationId: string, messageId: string) => Promise<void>;
  startSearch: (conversationId: string, query: string) => Promise<void>;
  clearSearch: () => void;
}

const ackTimers = new Map<string, number>();

function optimisticMessage(conversationId: string, content: string): ChatMessage {
  return {
    id: `local-${crypto.randomUUID()}`,
    conversationId,
    sender: null,
    clientMessageId: crypto.randomUUID(),
    sequenceNumber: 0,
    type: 'TEXT',
    content,
    editedAt: null,
    deletedAt: null,
    createdAt: new Date().toISOString(),
    status: 'SENDING',
  };
}

function replaceInOutbox(
  outbox: Record<string, ChatMessage[]>,
  conversationId: string,
  clientMessageId: string | null,
  update: (message: ChatMessage) => ChatMessage | null,
): Record<string, ChatMessage[]> {
  const next = (outbox[conversationId] ?? [])
    .map((message) => (message.clientMessageId === clientMessageId ? update(message) : message))
    .filter((message): message is ChatMessage => message !== null);

  return { ...outbox, [conversationId]: next };
}

function clearAckTimer(clientMessageId: string): void {
  const timer = ackTimers.get(clientMessageId);
  if (timer !== undefined) {
    window.clearTimeout(timer);
    ackTimers.delete(clientMessageId);
  }
}


export const useChatStore = create<ChatState>((set) => ({
  outbox: {},

  send: async (conversationId, content) => {
    const trimmed = content.trim();
    if (!trimmed) return;

    const message = optimisticMessage(conversationId, trimmed);
    set((state) => ({
      outbox: {
        ...state.outbox,
        [conversationId]: [...(state.outbox[conversationId] ?? []), message],
      },
    }));

    await deliver(conversationId, message, set);
  },

  retry: async (conversationId, message) => {
    set((state) => ({
      outbox: replaceInOutbox(state.outbox, conversationId, message.clientMessageId, (current) => ({
        ...current,
        status: 'SENDING',
      })),
    }));

    await deliver(conversationId, message, set);
  },

  confirm: (clientMessageId) => {
    if (!clientMessageId) return;

    clearAckTimer(clientMessageId);
    set((state) => {
      const next: Record<string, ChatMessage[]> = {};

      for (const [conversationId, messages] of Object.entries(state.outbox)) {
        next[conversationId] = messages.filter(
          (message) => message.clientMessageId !== clientMessageId,
        );
      }

      return { outbox: next };
    });
  },

  editingMessage: null,
  deletingMessage: null,
  searching: false,
  searchQuery: '',
  searchResults: [],

  editMessage: async (conversationId, messageId, content) => {
    set({ editingMessage: messageId });

    try {
      await editMessageRequest(conversationId, messageId, content);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['messages', conversationId] }),
        queryClient.invalidateQueries({ queryKey: ['conversations'] }),
      ]);
    } catch {
      // ignored - keep UI in last known state
    } finally {
      set({ editingMessage: null });
    }
  },

  deleteMessage: async (conversationId, messageId) => {
    set({ deletingMessage: messageId });

    try {
      await deleteMessageRequest(conversationId, messageId);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['messages', conversationId] }),
        queryClient.invalidateQueries({ queryKey: ['conversations'] }),
      ]);
    } catch {
      // ignored - keep UI in last known state
    } finally {
      set({ deletingMessage: null });
    }
  },

  startSearch: async (conversationId, query) => {
    set({ searching: true, searchQuery: query, searchResults: [] });

    try {
      const results = await searchMessagesRequest(conversationId, query);
      set({ searching: false, searchResults: results.items || [] });
    } catch {
      set({ searching: false, searchResults: [] });
    }
  },

  clearSearch: () => {
    set({ searching: false, searchQuery: '', searchResults: [] });
  },
}));

async function deliver(
  conversationId: string,
  message: ChatMessage,
  set: (updater: (state: ChatState) => Partial<ChatState>) => void,
): Promise<void> {
  if (!message.clientMessageId || !message.content) return;

  // Use the REST API helper so session cookies and CSRF headers are included.
  try {
    await sendMessageRequest(conversationId, {
      clientMessageId: message.clientMessageId,
      type: 'TEXT',
      content: message.content,
    });

    // The server row is authoritative; drop the optimistic copy and reload the thread.
    clearAckTimer(message.clientMessageId);
    set((state) => ({
      outbox: replaceInOutbox(state.outbox, conversationId, message.clientMessageId, () => null),
    }));

    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['messages', conversationId] }),
      queryClient.invalidateQueries({ queryKey: ['conversations'] }),
    ]);
  } catch {
    set((state) => ({
      outbox: replaceInOutbox(state.outbox, conversationId, message.clientMessageId, (current) => ({
        ...current,
        status: 'FAILED',
      })),
    }));
  }
}