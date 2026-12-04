import { useEffect, useMemo, useRef, useState } from 'react';
import { useInfiniteQuery, useMutation, useQuery } from '@tanstack/react-query';
import { AlertCircle, Loader2 } from 'lucide-react';
import { MessageBubble } from '@/components/app/MessageBubble';
import { fetchConversationAttachments } from '@/lib/api/attachments';
import { fetchMessages } from '@/lib/api/conversations';
import {
  addReactionRequest,
  fetchConversationReactions,
  removeReactionRequest,
} from '@/lib/api/reactions';
import { fetchConversationReplies } from '@/lib/api/replies';
import { queryClient } from '@/lib/queryClient';
import { formatDayLabel } from '@/lib/utils';
import { useChatStore } from '@/stores/useChatStore';
import { useRealtimeStore } from '@/stores/useRealtimeStore';
import type {
  ChatMessage,
  Conversation,
  MessageAttachment,
  MessagePage,
  MessageReaction,
  MessageReply,
} from '@/types';

interface ChatWindowProps {
  conversation: Conversation;
  currentUserId: string;
}

interface DayGroup {
  key: string;
  label: string;
  messages: ChatMessage[];
}

const NO_MESSAGES: ChatMessage[] = [];

export function ChatWindow({ conversation, currentUserId }: ChatWindowProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [loadingOlder, setLoadingOlder] = useState(false);

  const messagesQuery = useInfiniteQuery({
    queryKey: ['messages', conversation.id],
    queryFn: ({ pageParam, signal }) =>
      fetchMessages(conversation.id, pageParam as number | undefined, signal),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (lastPage: MessagePage) =>
      lastPage.hasMore && lastPage.nextCursor ? Number(lastPage.nextCursor) : undefined,
  });

  // Reactions, replies and attachments are REST-only, so poll while the thread is open to pick
  // up other participants' changes without a manual refresh.
  const reactionsQuery = useQuery({
    queryKey: ['reactions', conversation.id],
    queryFn: ({ signal }) => fetchConversationReactions(conversation.id, signal),
    refetchInterval: 15_000,
  });
  const repliesQuery = useQuery({
    queryKey: ['replies', conversation.id],
    queryFn: ({ signal }) => fetchConversationReplies(conversation.id, signal),
    refetchInterval: 15_000,
  });
  const attachmentsQuery = useQuery({
    queryKey: ['attachments', conversation.id],
    queryFn: ({ signal }) => fetchConversationAttachments(conversation.id, signal),
    refetchInterval: 30_000,
  });

  const outbox = useChatStore((state) => state.outbox[conversation.id] ?? NO_MESSAGES);
  const retry = useChatStore((state) => state.retry);
  const setReplyingTo = useChatStore((state) => state.setReplyingTo);

  const reactionsByMessage = useMemo(() => {
    const map = new Map<string, MessageReaction[]>();
    for (const reaction of reactionsQuery.data ?? []) {
      const list = map.get(reaction.messageId) ?? [];
      list.push(reaction);
      map.set(reaction.messageId, list);
    }
    return map;
  }, [reactionsQuery.data]);

  const replyByMessage = useMemo(() => {
    const map = new Map<string, MessageReply>();
    for (const reply of repliesQuery.data ?? []) map.set(reply.messageId, reply);
    return map;
  }, [repliesQuery.data]);

  const attachmentsByMessage = useMemo(() => {
    const map = new Map<string, MessageAttachment[]>();
    for (const attachment of attachmentsQuery.data ?? []) {
      const list = map.get(attachment.messageId) ?? [];
      list.push(attachment);
      map.set(attachment.messageId, list);
    }
    return map;
  }, [attachmentsQuery.data]);

  const reactMutation = useMutation({
    mutationFn: async ({ message, emoji }: { message: ChatMessage; emoji: string }) => {
      const mine = (reactionsQuery.data ?? []).some(
        (reaction) =>
          reaction.messageId === message.id &&
          reaction.emoji === emoji &&
          reaction.userId === currentUserId,
      );

      if (mine) await removeReactionRequest(message.id, emoji);
      else await addReactionRequest(message.id, emoji);
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['reactions', conversation.id] }),
  });
  const sendDelivered = useRealtimeStore((state) => state.sendDelivered);
  const sendRead = useRealtimeStore((state) => state.sendRead);

  const messages = useMemo(() => {
    const pages = messagesQuery.data?.pages ?? [];
    const serverMessages = [...pages].reverse().flatMap((page) => page.items);
    const serverIds = new Set(serverMessages.map((message) => message.id));
    const pending = outbox.filter((message) => !serverIds.has(message.id));

    return [...serverMessages, ...pending];
  }, [messagesQuery.data, outbox]);

  const groups = useMemo<DayGroup[]>(() => {
    const result: DayGroup[] = [];

    for (const message of messages) {
      const key = new Date(message.createdAt).toDateString();
      const current = result[result.length - 1];

      if (current && current.key === key) {
        current.messages.push(message);
      } else {
        result.push({
          key,
          label: formatDayLabel(message.createdAt),
          messages: [message],
        });
      }
    }

    return result;
  }, [messages]);

  const lastMessageId = messages[messages.length - 1]?.id;

  const lastIncomingSequence = useMemo(
    () =>
      messages.reduce(
        (highest, message) =>
          message.sender?.id !== currentUserId
            ? Math.max(highest, message.sequenceNumber)
            : highest,
        0,
      ),
    [messages, currentUserId],
  );

  useEffect(() => {
    const element = scrollRef.current;
    if (element) element.scrollTop = element.scrollHeight;
  }, [conversation.id, lastMessageId]);

  // Opening a thread is delivery + read for everything currently visible.
  useEffect(() => {
    if (lastIncomingSequence <= 0) return;
    sendDelivered(conversation.id, lastIncomingSequence);
    if (document.visibilityState === 'visible') {
      sendRead(conversation.id, lastIncomingSequence);
    }
  }, [conversation.id, lastIncomingSequence, sendDelivered, sendRead]);

  async function loadOlder() {
    const element = scrollRef.current;
    const previousHeight = element?.scrollHeight ?? 0;
    const previousTop = element?.scrollTop ?? 0;

    setLoadingOlder(true);
    try {
      await messagesQuery.fetchNextPage();
    } finally {
      setLoadingOlder(false);
    }

    requestAnimationFrame(() => {
      if (element) {
        element.scrollTop = element.scrollHeight - previousHeight + previousTop;
      }
    });
  }

  if (messagesQuery.isPending) {
    return (
      <div
        className="scrollbar-slim min-h-0 flex-1 overflow-y-auto bg-dots px-3 py-4 sm:px-6"
        aria-label="Loading messages"
        role="status"
      >
        <div className="mx-auto flex max-w-3xl flex-col gap-3">
          {[0, 1, 2, 3].map((index) => (
            <div
              key={index}
              className={`h-10 w-2/3 animate-pulse-soft rounded-2xl bg-white/[0.05] ${
                index % 2 === 0 ? 'self-start' : 'self-end'
              }`}
            />
          ))}
        </div>
      </div>
    );
  }

  if (messagesQuery.isError) {
    return (
      <div className="flex min-h-0 flex-1 flex-col items-center justify-center bg-dots px-6 text-center">
        <AlertCircle className="h-6 w-6 text-danger-400" aria-hidden="true" />
        <p className="mt-2 text-sm font-medium text-mist-200">Could not load messages</p>
        <p className="mt-1 text-xs text-mist-500">Check your connection and try again.</p>
        <button
          type="button"
          onClick={() => void messagesQuery.refetch()}
          className="mt-4 rounded-lg border border-white/10 bg-white/[0.04] px-3 py-1.5 text-xs font-medium text-mist-200 hover:bg-white/[0.08]"
        >
          Retry
        </button>
      </div>
    );
  }

  return (
    <div
      ref={scrollRef}
      className="scrollbar-slim min-h-0 flex-1 overflow-y-auto bg-dots px-3 py-4 sm:px-6"
      role="log"
      aria-label={`Conversation with ${conversation.title}`}
      aria-live="polite"
    >
      <div className="mx-auto flex max-w-3xl flex-col">
        {messagesQuery.hasNextPage ? (
          <div className="mb-2 flex justify-center">
            <button
              type="button"
              onClick={() => void loadOlder()}
              disabled={loadingOlder}
              className="inline-flex items-center gap-2 rounded-full border border-white/[0.07] bg-ink-900/80 px-3 py-1.5 text-[10.5px] font-medium text-mist-400 transition-colors hover:bg-white/[0.05] hover:text-mist-200 disabled:cursor-wait"
            >
              {loadingOlder ? (
                <Loader2 className="h-3 w-3 animate-spin" aria-hidden="true" />
              ) : null}
              {loadingOlder ? 'Loading earlier messages…' : 'Load earlier messages'}
            </button>
          </div>
        ) : null}

        {groups.map((group) => (
          <section key={group.key} aria-label={group.label}>
            <div className="my-4 flex items-center justify-center">
              <span className="rounded-full border border-white/[0.06] bg-ink-900/80 px-2.5 py-0.5 text-[10px] font-medium text-mist-500 backdrop-blur">
                {group.label}
              </span>
            </div>

            {group.messages.map((message, index) => {
              const previous = group.messages[index - 1];
              const compact =
                previous !== undefined &&
                previous.sender?.id === message.sender?.id &&
                new Date(message.createdAt).getTime() -
                  new Date(previous.createdAt).getTime() <
                  5 * 60_000;

              return (
                <MessageBubble
                  key={message.id}
                  message={message}
                  isMine={message.sender?.id === currentUserId}
                  isGroup={conversation.type === 'GROUP'}
                  compact={compact}
                  reactions={reactionsByMessage.get(message.id)}
                  reply={replyByMessage.get(message.id)}
                  attachments={attachmentsByMessage.get(message.id)}
                  currentUserId={currentUserId}
                  onRetry={(failedMessage) => void retry(conversation.id, failedMessage)}
                  onReply={setReplyingTo}
                  onReact={(target, emoji) => reactMutation.mutate({ message: target, emoji })}
                  onJumpToMessage={(messageId) => {
                    document
                      .getElementById(`message-${messageId}`)
                      ?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  }}
                />
              );
            })}
          </section>
        ))}

        {messages.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-20 text-center">
            <p className="text-sm font-medium text-mist-200">No messages yet</p>
            <p className="mt-1 text-xs text-mist-500">Say hello to start this conversation.</p>
          </div>
        ) : null}
      </div>
    </div>
  );
}
