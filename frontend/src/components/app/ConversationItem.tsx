import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { cn, formatRelative } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import type { Conversation } from '@/types';

interface ConversationItemProps {
  conversation: Conversation;
  active: boolean;
  onSelect: (id: string) => void;
}

export function ConversationItem({ conversation, active, onSelect }: ConversationItemProps) {
  const currentUserId = useAuthStore((state) => state.user?.id);
  const unread = conversation.unreadCount > 0;

  const preview = conversation.lastMessage?.content?.trim() || 'No messages yet';
  const sentByMe = conversation.lastMessage?.sender?.id === currentUserId;
  const timestamp = conversation.lastMessageAt ?? conversation.createdAt;

  return (
    <button
      type="button"
      onClick={() => onSelect(conversation.id)}
      aria-current={active ? 'true' : undefined}
      aria-label={`Open conversation ${conversation.title}${unread ? `, ${conversation.unreadCount} unread` : ''}`}
      className={cn(
        'group relative flex w-full items-center gap-3 rounded-xl px-2.5 py-2.5 text-left transition-colors',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/70',
        active
          ? 'bg-white/[0.06] ring-1 ring-white/[0.08]'
          : 'hover:bg-white/[0.035] ring-1 ring-transparent',
      )}
    >
      {active ? (
        <span
          className="absolute left-0 top-1/2 h-6 w-[3px] -translate-y-1/2 rounded-r-full bg-gradient-to-b from-brand-400 to-accent-400"
          aria-hidden="true"
        />
      ) : null}

      <ProfileAvatar
        name={conversation.title}
        src={conversation.type === 'GROUP' ? conversation.avatarUrl : conversation.otherUser?.avatarUrl}
        size="lg"
      />

      <div className="min-w-0 flex-1">
        <div className="flex items-baseline justify-between gap-2">
          <span
            className={cn(
              'truncate text-[13.5px]',
              unread ? 'font-semibold text-white' : 'font-medium text-mist-100',
            )}
          >
            {conversation.title}
          </span>
          <span className="shrink-0 text-[10.5px] text-mist-500">
            {formatRelative(timestamp)}
          </span>
        </div>

        <div className="mt-0.5 flex items-center justify-between gap-2">
          <span className={cn('truncate text-[12px]', unread ? 'text-mist-300' : 'text-mist-500')}>
            {sentByMe ? 'You: ' : ''}
            {preview}
          </span>

          {unread ? (
            <span className="flex h-[18px] min-w-[18px] shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-brand-500 to-brand-600 px-1 text-[10px] font-semibold text-white shadow-[0_2px_8px_rgba(124,108,247,0.35)]">
              {conversation.unreadCount > 99 ? '99+' : conversation.unreadCount}
              <span className="sr-only"> unread messages</span>
            </span>
          ) : null}
        </div>
      </div>
    </button>
  );
}
