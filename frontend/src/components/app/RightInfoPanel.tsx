import { useMutation, useQuery } from '@tanstack/react-query';
import {
  BellOff,
  Loader2,
  LogOut,
  Search,
  ShieldCheck,
  UserPlus,
  X,
} from 'lucide-react';
import { GroupInfoPanel } from '@/components/app/GroupInfoPanel';
import { Badge } from '@/components/ui/Badge';
import { IconButton } from '@/components/ui/IconButton';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { useToast } from '@/components/ui/toastStore';
import {
  blockUserRequest,
  fetchBlockedUsers,
  unblockUserRequest,
} from '@/lib/api/moderation';
import { queryClient } from '@/lib/queryClient';
import { useAuthStore } from '@/stores/useAuthStore';
import type { Conversation } from '@/types';

interface RightInfoPanelProps {
  conversation: Conversation;
  onClose: () => void;
}

export function RightInfoPanel({ conversation, onClose }: RightInfoPanelProps) {
  const { toast } = useToast();
  const currentUserId = useAuthStore((state) => state.user?.id);
  const otherUserId = conversation.otherUser?.id;

  const blockedQuery = useQuery({
    queryKey: ['blocked-users'],
    queryFn: ({ signal }) => fetchBlockedUsers(signal),
    enabled: conversation.type === 'DIRECT',
  });

  const isBlocked = !!otherUserId && (blockedQuery.data ?? []).includes(otherUserId);

  const blockMutation = useMutation({
    mutationFn: async () => {
      if (!otherUserId) return;
      if (isBlocked) await unblockUserRequest(otherUserId);
      else await blockUserRequest(otherUserId);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['blocked-users'] });
      toast({
        title: isBlocked
          ? `${conversation.title} is unblocked`
          : `${conversation.title} is blocked`,
        description: isBlocked
          ? 'You can send and receive messages again.'
          : 'Neither of you can send new messages in this thread.',
        tone: 'success',
      });
    },
    onError: () =>
      toast({ title: 'Could not update block status', tone: 'error' }),
  });

  const soon = (title: string, description: string) => toast({ title, description, tone: 'info' });

  if (conversation.type === 'GROUP') {
    return <GroupInfoPanel conversation={conversation} onClose={onClose} />;
  }

  return (
    <aside
      className="flex h-full w-full flex-col border-l border-white/[0.06] bg-ink-900"
      aria-label="Conversation details"
    >
      <header className="flex h-16 shrink-0 items-center justify-between border-b border-white/[0.06] px-4">
        <h2 className="text-sm font-semibold text-white">Conversation details</h2>
        <IconButton label="Close details" onClick={onClose}>
          <X className="h-[18px] w-[18px]" />
        </IconButton>
      </header>

      <div className="scrollbar-slim min-h-0 flex-1 overflow-y-auto">
        <div className="border-b border-white/[0.06] px-5 py-6 text-center">
          <div className="mx-auto w-fit">
            <ProfileAvatar
              name={conversation.title}
              src={conversation.otherUser?.avatarUrl}
              size="2xl"
            />
          </div>
          <h3 className="mt-3 font-display text-lg font-semibold text-white">
            {conversation.title}
          </h3>
          <p className="mt-0.5 text-xs text-mist-400">
            {conversation.otherUser
              ? `@${conversation.otherUser.username}`
              : 'Direct message'}
          </p>
          <div className="mt-3 flex justify-center">
            <Badge tone="muted" dot>
              Direct message
            </Badge>
          </div>

          <div className="mt-5 grid grid-cols-3 gap-2">
            {[
              { icon: BellOff, label: 'Mute' },
              { icon: Search, label: 'Search' },
              { icon: UserPlus, label: 'Add people' },
            ].map(({ icon: Icon, label }) => (
              <button
                key={label}
                type="button"
                onClick={() =>
                  soon(`${label} is not available yet`, 'These actions arrive in a later phase.')
                }
                className="flex flex-col items-center gap-1.5 rounded-xl border border-white/[0.06] bg-white/[0.02] px-2 py-2.5 text-[10.5px] text-mist-400 transition-colors hover:border-white/15 hover:bg-white/[0.05] hover:text-mist-200"
              >
                <Icon className="h-4 w-4" aria-hidden="true" />
                {label}
              </button>
            ))}
          </div>
        </div>

        <section className="border-b border-white/[0.06] px-5 py-4" aria-labelledby="about-heading">
          <h4
            id="about-heading"
            className="text-[11px] font-semibold uppercase tracking-wider text-mist-500"
          >
            About
          </h4>
                      <p className="mt-2 text-[12.5px] leading-relaxed text-mist-300">
            A direct conversation. Messages are persisted server-side, ordered by a
            conversation sequence and delivered in realtime.
          </p>
          <dl className="mt-3 space-y-2 text-[11.5px]">
            <div className="flex items-center justify-between gap-3">
              <dt className="text-mist-500">History</dt>
              <dd className="text-mist-300">PostgreSQL</dd>
            </div>
            <div className="flex items-center justify-between gap-3">
              <dt className="text-mist-500">Ordering</dt>
              <dd className="text-mist-300">Server sequence</dd>
            </div>
            <div className="flex items-center justify-between gap-3">
              <dt className="text-mist-500">Delivery</dt>
              <dd className="text-mist-300">WebSocket · REST sync</dd>
            </div>
          </dl>
        </section>

        <section className="border-b border-white/[0.06] px-3 py-4" aria-labelledby="members-heading">
          <div className="flex items-center justify-between px-2">
            <h4
              id="members-heading"
              className="text-[11px] font-semibold uppercase tracking-wider text-mist-500"
            >
              Members · {conversation.participants.length}
            </h4>
          </div>

          <ul className="mt-2 space-y-0.5">
            {conversation.participants.map((member) => (
              <li
                key={member.id}
                className="flex items-center gap-2.5 rounded-lg px-2 py-1.5 hover:bg-white/[0.03]"
              >
                <ProfileAvatar name={member.displayName} src={member.avatarUrl} size="sm" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-[12px] font-medium text-mist-200">
                    {member.id === currentUserId ? 'You' : member.displayName}
                  </p>
                  <p className="truncate text-[10px] text-mist-500">@{member.username}</p>
                </div>
              </li>
            ))}
          </ul>
        </section>

        <section className="px-5 py-4">
          <div className="flex items-start gap-2 rounded-xl border border-white/[0.06] bg-white/[0.02] p-3">
            <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-online-400" aria-hidden="true" />
            <p className="text-[10.5px] leading-relaxed text-mist-500">
              Authorization is enforced per conversation on the server. Only participants can
              read or send messages in this thread.
            </p>
          </div>

          {otherUserId ? (
            <button
              type="button"
              onClick={() => blockMutation.mutate()}
              disabled={blockMutation.isPending}
              className="mt-2 flex w-full items-center gap-2 rounded-xl px-3 py-2.5 text-[11.5px] font-medium text-danger-400 transition-colors hover:bg-danger-400/10 disabled:opacity-60"
            >
              {blockMutation.isPending ? (
                <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
              ) : (
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
              )}
              {isBlocked ? 'Unblock contact' : 'Block contact'}
            </button>
          ) : null}
          {isBlocked ? (
            <p className="mt-1 px-3 text-[10.5px] text-mist-500">
              You blocked this contact. New messages are blocked in both directions until you
              unblock them.
            </p>
          ) : null}
        </section>
      </div>
    </aside>
  );
}
