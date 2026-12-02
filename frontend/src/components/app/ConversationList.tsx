import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { MessageSquareDashed, Plus, Search, SquarePen, UsersRound, X } from 'lucide-react';
import { ConversationItem } from '@/components/app/ConversationItem';
import { RealtimeStatus } from '@/components/app/RealtimeStatus';
import { Logo } from '@/components/ui/Logo';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { IconButton } from '@/components/ui/IconButton';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import type { Conversation } from '@/types';

type Filter = 'all' | 'unread';

interface ConversationListProps {
  conversations: Conversation[];
  activeId: string | null;
  onSelect: (id: string) => void;
  loading: boolean;
  error: boolean;
  onRetry: () => void;
  onNewChat: () => void;
}

export function ConversationList({
  conversations,
  activeId,
  onSelect,
  loading,
  error,
  onRetry,
  onNewChat,
}: ConversationListProps) {
  const user = useAuthStore((state) => state.user);
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<Filter>('all');

  const unreadTotal = conversations.reduce((total, item) => total + item.unreadCount, 0);

  const visible = useMemo(() => {
    const normalized = query.trim().toLowerCase();

    return conversations.filter((conversation) => {
      if (filter === 'unread' && conversation.unreadCount === 0) return false;
      if (!normalized) return true;

      return (
        conversation.title.toLowerCase().includes(normalized) ||
        (conversation.lastMessage?.content ?? '').toLowerCase().includes(normalized)
      );
    });
  }, [conversations, filter, query]);

  const filters: Array<{ id: Filter; label: string; count?: number }> = [
    { id: 'all', label: 'All' },
    { id: 'unread', label: 'Unread', count: unreadTotal },
  ];

  return (
    <div className="flex h-full min-h-0 min-w-0 w-full flex-col bg-ink-900">
      <div className="border-b border-white/[0.06] px-4 pb-3 pt-4">
        <div className="mb-4 flex items-center justify-between md:hidden">
          <Logo size={28} to="/" />
          <Link
            to="/app/settings"
            className="rounded-full focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
            aria-label="Open settings"
          >
            <ProfileAvatar
              name={user?.displayName ?? 'Your profile'}
              src={user?.avatarUrl}
              presence="online"
              showPresence
              size="sm"
            />
          </Link>
        </div>

        <div className="flex items-center justify-between gap-2">
          <div className="flex items-baseline gap-2">
            <h1 className="font-display text-xl font-semibold tracking-tight text-white">Messages</h1>
            {unreadTotal > 0 ? (
              <span className="rounded-full bg-brand-500/15 px-2 py-0.5 text-[11px] font-medium text-brand-300">
                {unreadTotal} new
              </span>
            ) : null}
          </div>
          <div className="flex items-center gap-0.5">
            <IconButton
              label="Create a group"
              onClick={() => navigate('/app/new-group')}
            >
              <UsersRound className="h-[18px] w-[18px]" />
            </IconButton>
            <IconButton label="Start a new chat" onClick={onNewChat}>
              <SquarePen className="h-[18px] w-[18px]" />
            </IconButton>
          </div>
        </div>

        <div className="relative mt-3">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-mist-500"
            aria-hidden="true"
          />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search conversations"
            aria-label="Search conversations"
            className="h-9 w-full rounded-lg border border-white/[0.07] bg-ink-850 pl-9 pr-9 text-[13px] text-mist-100 placeholder:text-mist-500 transition-colors focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10 [&::-webkit-search-cancel-button]:hidden"
          />
          {query ? (
            <button
              type="button"
              onClick={() => setQuery('')}
              className="absolute right-2 top-1/2 flex h-5 w-5 -translate-y-1/2 items-center justify-center rounded text-mist-500 hover:bg-white/5 hover:text-mist-200"
              aria-label="Clear search"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          ) : null}
        </div>

        <div className="mt-3 flex gap-1" role="group" aria-label="Filter conversations">
          {filters.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setFilter(item.id)}
              aria-pressed={filter === item.id}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-[11.5px] font-medium transition-colors',
                filter === item.id
                  ? 'bg-brand-500/15 text-brand-300'
                  : 'text-mist-500 hover:bg-white/[0.04] hover:text-mist-200',
              )}
            >
              {item.label}
              {item.count ? <span className="text-[10px] opacity-80">{item.count}</span> : null}
            </button>
          ))}
        </div>
      </div>

      <div className="scrollbar-slim min-h-0 flex-1 overflow-y-auto px-2 py-2">
        {loading ? (
          <div className="space-y-1 px-1 py-1" aria-label="Loading conversations" role="status">
            {[0, 1, 2, 3].map((index) => (
              <div key={index} className="flex items-center gap-3 rounded-xl px-2 py-3">
                <span className="h-12 w-12 animate-pulse-soft rounded-full bg-white/[0.05]" />
                <span className="flex-1 space-y-2">
                  <span className="block h-3 w-1/2 animate-pulse-soft rounded bg-white/[0.06]" />
                  <span className="block h-2.5 w-3/4 animate-pulse-soft rounded bg-white/[0.04]" />
                </span>
              </div>
            ))}
          </div>
        ) : error ? (
          <div className="flex h-full flex-col items-center justify-center px-6 py-12 text-center">
            <p className="text-sm font-medium text-mist-200">Could not load conversations</p>
            <p className="mt-1 text-xs leading-relaxed text-mist-500">
              Check your connection and try again.
            </p>
            <button
              type="button"
              onClick={onRetry}
              className="mt-4 rounded-lg border border-white/10 bg-white/[0.04] px-3 py-1.5 text-xs font-medium text-mist-200 transition-colors hover:bg-white/[0.08]"
            >
              Retry
            </button>
          </div>
        ) : conversations.length === 0 ? (
          <div className="flex h-full flex-col items-center justify-center px-6 py-12 text-center">
            <span className="flex h-11 w-11 items-center justify-center rounded-2xl border border-white/[0.07] bg-white/[0.03] text-mist-500">
              <MessageSquareDashed className="h-5 w-5" aria-hidden="true" />
            </span>
            <p className="mt-3 text-sm font-medium text-mist-200">No conversations yet</p>
            <p className="mt-1 text-xs leading-relaxed text-mist-500">
              Find someone by name or username and send the first message.
            </p>
            <button
              type="button"
              onClick={onNewChat}
              className="mt-4 inline-flex items-center gap-1.5 rounded-lg bg-brand-500/15 px-3 py-1.5 text-xs font-medium text-brand-300 transition-colors hover:bg-brand-500/25"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              New chat
            </button>
          </div>
        ) : visible.length > 0 ? (
          <div className="space-y-0.5">
            {visible.map((conversation) => (
              <ConversationItem
                key={conversation.id}
                conversation={conversation}
                active={conversation.id === activeId}
                onSelect={onSelect}
              />
            ))}
          </div>
        ) : (
          <div className="flex h-full flex-col items-center justify-center px-6 py-12 text-center">
            <span className="flex h-11 w-11 items-center justify-center rounded-2xl border border-white/[0.07] bg-white/[0.03] text-mist-500">
              <Search className="h-5 w-5" aria-hidden="true" />
            </span>
            <p className="mt-3 text-sm font-medium text-mist-200">No conversations found</p>
            <p className="mt-1 text-xs leading-relaxed text-mist-500">
              Try a different search term or switch back to all chats.
            </p>
            <button
              type="button"
              onClick={() => {
                setQuery('');
                setFilter('all');
              }}
              className="mt-4 rounded-lg border border-white/10 bg-white/[0.04] px-3 py-1.5 text-xs font-medium text-mist-200 transition-colors hover:bg-white/[0.08]"
            >
              Reset filters
            </button>
          </div>
        )}
      </div>

      <div className="border-t border-white/[0.06] px-4 py-2.5">
        <RealtimeStatus />
      </div>
    </div>
  );
}
