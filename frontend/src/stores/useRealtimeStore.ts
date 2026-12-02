import { create } from 'zustand';
import type { InfiniteData } from '@tanstack/react-query';
import { realtimeClient } from '@/lib/realtime/client';
import { queryClient } from '@/lib/queryClient';
import { useChatStore } from '@/stores/useChatStore';
import { useUiStore } from '@/stores/useUiStore';
import type {
  ChatMessage,
  ConnectionStatus,
  Conversation,
  GroupEvent,
  MessagePage,
  PresenceEvent,
  RealtimeEvent,
  TypingEvent,
} from '@/types';

interface TypingPerson {
  userId: string;
  displayName: string;
  expiresAt: number;
}

interface RealtimeState {
  status: ConnectionStatus;
  attempt: number;
  currentUserId: string | null;
  presence: Record<string, 'ONLINE' | 'OFFLINE'>;
  typing: Record<string, TypingPerson[]>;
  lastError: string | null;
  lastGroupEvent: GroupEvent | null;
  connect: (userId: string) => void;
  disconnect: () => void;
  retryNow: () => void;
  setActiveConversation: (conversationId: string | null, otherUserId: string | null) => void;
  sendTyping: (conversationId: string, typing: boolean) => void;
  sendDelivered: (conversationId: string, upToSequence: number) => void;
  sendRead: (conversationId: string, upToSequence: number) => void;
}

const typingTimers = new Map<string, number>();
const typingStopTimers = new Map<string, number>();
const lastTypingSent = new Map<string, number>();

function removeTyping(
  typing: Record<string, TypingPerson[]>,
  conversationId: string,
  userId: string,
): Record<string, TypingPerson[]> {
  const remaining = (typing[conversationId] ?? []).filter((person) => person.userId !== userId);
  return { ...typing, [conversationId]: remaining };
}

function upsertMessage(message: ChatMessage): void {
  queryClient.setQueryData<InfiniteData<MessagePage>>(['messages', message.conversationId], (data) => {
    if (!data || data.pages.length === 0) return data;

    const alreadyPresent = data.pages.some((page) =>
      page.items.some((item) => item.id === message.id),
    );
    if (alreadyPresent) return data;

    const newestPage = data.pages[0]!;
    const lastSequence = newestPage.items[newestPage.items.length - 1]?.sequenceNumber ?? 0;

    // Messages are sequence ordered. Out-of-order/older events are left to the next REST sync.
    if (message.sequenceNumber <= lastSequence) return data;

    return {
      ...data,
      pages: [
        { ...newestPage, items: [...newestPage.items, message] },
        ...data.pages.slice(1),
      ],
    };
  });
}

function applyReceipt(event: RealtimeEvent['receipt'], currentUserId: string | null): void {
  if (!event) return;

  const fullyRead = event.recipientCount > 0 && event.readCount >= event.recipientCount;
  const status: ChatMessage['status'] = fullyRead ? 'READ' : 'DELIVERED';

  queryClient.setQueryData<InfiniteData<MessagePage>>(
    ['messages', event.conversationId],
    (data) => {
      if (!data) return data;

      return {
        ...data,
        pages: data.pages.map((page) => ({
          ...page,
          items: page.items.map((message) => {
            if (message.sender?.id !== currentUserId) return message;
            if (message.sequenceNumber > event.upToSequence) return message;

            const currentRank = message.status === 'READ' ? 3 : message.status === 'DELIVERED' ? 2 : 1;
            const nextRank = status === 'READ' ? 3 : 2;
            const counts =
              message.sequenceNumber === event.upToSequence
                ? {
                    deliveredCount: event.deliveredCount,
                    readCount: event.readCount,
                    recipientCount: event.recipientCount,
                  }
                : {};
            return nextRank > currentRank
              ? { ...message, ...counts, status }
              : { ...message, ...counts };
          }),
        })),
      };
    },
  );

  queryClient.setQueryData<Conversation[]>(['conversations'], (conversations) => {
    if (!conversations) return conversations;
    return conversations.map((conversation) => {
      if (conversation.id !== event.conversationId || !conversation.lastMessage) return conversation;
      if (conversation.lastMessage.sender?.id !== currentUserId) return conversation;
      return {
        ...conversation,
        lastMessage: { ...conversation.lastMessage, status },
      };
    });
  });
}

export const useRealtimeStore = create<RealtimeState>((set, get) => ({
  status: 'CONNECTING',
  attempt: 0,
  currentUserId: null,
  presence: {},
  typing: {},
  lastError: null,
  lastGroupEvent: null,

  connect: (userId) => {
    set({ currentUserId: userId });
    realtimeClient.start({
      onStatus: (status, attempt) => set({ status, attempt }),
      onConnected: () => {
        set({ status: 'CONNECTED', attempt: 0, lastError: null });
        // REST sequence sync closes any gap created while the socket was down.
        void queryClient.invalidateQueries({ queryKey: ['conversations'] });
        void queryClient.invalidateQueries({ queryKey: ['messages'] });
      },
      onEvent: (event) => handleEvent(event, set, get),
    });
  },

  disconnect: () => {
    realtimeClient.stop();
    set({
      currentUserId: null,
      presence: {},
      typing: {},
      status: 'CONNECTING',
      lastGroupEvent: null,
    });
  },

  retryNow: () => realtimeClient.retryNow(),

  setActiveConversation: (conversationId, otherUserId) => {
    realtimeClient.setConversation(conversationId, otherUserId);
  },

  sendTyping: (conversationId, typing) => {
    const now = Date.now();

    if (!typing) {
      window.clearTimeout(typingStopTimers.get(conversationId));
      typingStopTimers.delete(conversationId);
      lastTypingSent.delete(conversationId);
      realtimeClient.publish('/app/chat.typing', { conversationId, typing: false });
      return;
    }

    const last = lastTypingSent.get(conversationId) ?? 0;
    if (now - last > 1_200) {
      lastTypingSent.set(conversationId, now);
      realtimeClient.publish('/app/chat.typing', { conversationId, typing: true });
    }

    window.clearTimeout(typingStopTimers.get(conversationId));
    typingStopTimers.set(
      conversationId,
      window.setTimeout(() => {
        typingStopTimers.delete(conversationId);
        lastTypingSent.delete(conversationId);
        realtimeClient.publish('/app/chat.typing', { conversationId, typing: false });
      }, 2_500),
    );
  },

  sendDelivered: (conversationId, upToSequence) => {
    if (upToSequence <= 0) return;
    realtimeClient.publish('/app/chat.delivered', { conversationId, upToSequence });
  },

  sendRead: (conversationId, upToSequence) => {
    if (upToSequence <= 0) return;
    realtimeClient.publish('/app/chat.read', { conversationId, upToSequence });
  },
}));

function handleEvent(
  event: RealtimeEvent,
  set: (partial: Partial<RealtimeState>) => void,
  get: () => RealtimeState,
): void {
  if (event.type === 'MESSAGE_CREATED' && event.message) {
    const message = event.message;
    const { currentUserId } = get();

    upsertMessage(message);
    useChatStore.getState().confirm(message.clientMessageId);

    void queryClient.invalidateQueries({ queryKey: ['conversations'] });

    if (message.sender?.id !== currentUserId) {
      useRealtimeStore.getState().sendDelivered(message.conversationId, message.sequenceNumber);

      const activeId = getActiveConversationId();
      if (activeId === message.conversationId && document.visibilityState === 'visible') {
        useRealtimeStore.getState().sendRead(message.conversationId, message.sequenceNumber);
      }
    }
    return;
  }

  if (event.type === 'RECEIPT') {
    applyReceipt(event.receipt, get().currentUserId);
    return;
  }

  if (event.type === 'GROUP_UPDATED' && event.group) {
    const group = event.group;
    const currentUserId = get().currentUserId;
    set({ lastGroupEvent: group });

    void queryClient.invalidateQueries({ queryKey: ['conversations'] });
    void queryClient.invalidateQueries({ queryKey: ['group-members', group.conversationId] });

    const removedSelf =
      (group.action === 'REMOVED' && group.targetUserId === currentUserId) ||
      (group.action === 'LEFT' && group.actorId === currentUserId);

    if (removedSelf) {
      queryClient.setQueryData<Conversation[]>(['conversations'], (conversations) =>
        conversations?.filter((conversation) => conversation.id !== group.conversationId),
      );

      if (useUiStore.getState().activeConversationId === group.conversationId) {
        useUiStore.getState().clearActiveConversation();
      }
    }
    return;
  }

  if (event.type === 'PRESENCE' && event.presence) {
    const presence: PresenceEvent = event.presence;
    set({ presence: { ...get().presence, [presence.userId]: presence.status } });
    return;
  }

  if ((event.type === 'TYPING_STARTED' || event.type === 'TYPING_STOPPED') && event.typing) {
    const typing: TypingEvent = event.typing;
    if (typing.userId === get().currentUserId) return;

    if (event.type === 'TYPING_STOPPED') {
      window.clearTimeout(typingTimers.get(`${typing.conversationId}:${typing.userId}`));
      set({ typing: removeTyping(get().typing, typing.conversationId, typing.userId) });
      return;
    }

    const current = get().typing[typing.conversationId] ?? [];
    const next = [
      ...current.filter((person) => person.userId !== typing.userId),
      {
        userId: typing.userId,
        displayName: typing.displayName,
        expiresAt: new Date(typing.expiresAt).getTime(),
      },
    ];
    set({ typing: { ...get().typing, [typing.conversationId]: next } });

    // Local safety net in case TYPING_STOPPED is lost.
    const key = `${typing.conversationId}:${typing.userId}`;
    window.clearTimeout(typingTimers.get(key));
    typingTimers.set(
      key,
      window.setTimeout(() => {
        typingTimers.delete(key);
        set({ typing: removeTyping(get().typing, typing.conversationId, typing.userId) });
      }, Math.max(1_000, new Date(typing.expiresAt).getTime() - Date.now() + 1_000)),
    );
    return;
  }

  if (event.type === 'ERROR') {
    set({ lastError: event.error?.message ?? 'Realtime request rejected.' });
  }
}

/** The UI store owns the active id; read lazily to avoid an import cycle at module init. */
function getActiveConversationId(): string | null {
  return useUiStore.getState().activeConversationId;
}
