import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  Check,
  Loader2,
  LogOut,
  Save,
  Search,
  Shield,
  ShieldCheck,
  ShieldOff,
  UserMinus,
  UserPlus,
  X,
} from 'lucide-react';
import { Badge } from '@/components/ui/Badge';
import { IconButton } from '@/components/ui/IconButton';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { useToast } from '@/components/ui/toastStore';
import { ApiError } from '@/lib/api/client';
import { searchUsers } from '@/lib/api/auth';
import {
  addGroupMembersRequest,
  fetchGroupMembers,
  leaveGroupRequest,
  removeGroupMemberRequest,
  updateGroupMemberRoleRequest,
  updateGroupRequest,
} from '@/lib/api/groups';
import { queryClient } from '@/lib/queryClient';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import { useRealtimeStore } from '@/stores/useRealtimeStore';
import type { Conversation, ConversationMember } from '@/types';

interface GroupInfoPanelProps {
  conversation: Conversation;
  onClose: () => void;
}

export function GroupInfoPanel({ conversation, onClose }: GroupInfoPanelProps) {
  const { toast } = useToast();
  const currentUserId = useAuthStore((state) => state.user?.id);
  const lastGroupEvent = useRealtimeStore((state) => state.lastGroupEvent);

  const isAdmin =
    conversation.currentUserRole === 'ADMIN' || conversation.currentUserRole === 'OWNER';
  const adminCount = conversation.members.filter(
    (member) => member.role === 'ADMIN' || member.role === 'OWNER',
  ).length;

  const [title, setTitle] = useState(conversation.title);
  const [description, setDescription] = useState(conversation.description ?? '');
  const [avatarUrl, setAvatarUrl] = useState(conversation.avatarUrl ?? '');
  const [addOpen, setAddOpen] = useState(false);
  const [removeTarget, setRemoveTarget] = useState<string | null>(null);
  const [confirmLeave, setConfirmLeave] = useState(false);

  const membersQuery = useQuery({
    queryKey: ['group-members', conversation.id],
    queryFn: ({ signal }) => fetchGroupMembers(conversation.id, signal),
  });

  const members: ConversationMember[] =
    membersQuery.data ?? (conversation.members ?? []).map((member) => member);

  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ['conversations'] }),
      queryClient.invalidateQueries({ queryKey: ['group-members', conversation.id] }),
    ]);

  function showError(error: unknown, fallback: string) {
    toast({
      title: fallback,
      description: error instanceof ApiError ? error.detail : 'Try again in a moment.',
      tone: 'error',
    });
  }

  const updateGroup = useMutation({
    mutationFn: () =>
      updateGroupRequest(conversation.id, {
        title: title.trim(),
        description: description.trim() || undefined,
        avatarUrl: avatarUrl.trim() || undefined,
      }),
    onSuccess: async () => {
      await refresh();
      toast({ title: 'Group updated', tone: 'success' });
    },
    onError: (error) => showError(error, 'Could not update the group'),
  });

  const removeMember = useMutation({
    mutationFn: (userId: string) => removeGroupMemberRequest(conversation.id, userId),
    onSuccess: async () => {
      setRemoveTarget(null);
      await refresh();
      toast({ title: 'Member removed', tone: 'success' });
    },
    onError: (error) => showError(error, 'Could not remove that member'),
  });

  const changeRole = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: 'ADMIN' | 'MEMBER' }) =>
      updateGroupMemberRoleRequest(conversation.id, userId, role),
    onSuccess: async () => {
      await refresh();
      toast({ title: 'Member role updated', tone: 'success' });
    },
    onError: (error) => showError(error, 'Could not change that role'),
  });

  const leaveGroup = useMutation({
    mutationFn: () => leaveGroupRequest(conversation.id),
    onSuccess: async () => {
      await refresh();
      onClose();
      toast({ title: 'You left the group', tone: 'success' });
    },
    onError: (error) => showError(error, 'Could not leave the group'),
  });

  const eventForThisGroup =
    lastGroupEvent?.conversationId === conversation.id ? lastGroupEvent : null;

  return (
    <aside
      className="flex h-full w-full flex-col border-l border-white/[0.06] bg-ink-900"
      aria-label="Group information"
    >
      <header className="flex h-16 shrink-0 items-center justify-between border-b border-white/[0.06] px-4">
        <h2 className="text-sm font-semibold text-white">Group information</h2>
        <IconButton label="Close group information" onClick={onClose}>
          <X className="h-[18px] w-[18px]" />
        </IconButton>
      </header>

      <div className="scrollbar-slim min-h-0 flex-1 overflow-y-auto">
        <div className="border-b border-white/[0.06] px-5 py-5 text-center">
          <div className="mx-auto w-fit">
            <ProfileAvatar name={conversation.title} src={conversation.avatarUrl} size="2xl" />
          </div>
          <h3 className="mt-3 font-display text-lg font-semibold text-white">
            {conversation.title}
          </h3>
          <p className="mt-0.5 text-xs text-mist-400">
            Group · {members.length} members
          </p>
          <div className="mt-2 flex justify-center">
            <Badge tone={isAdmin ? 'brand' : 'muted'} dot>
              {isAdmin ? 'You are an admin' : 'You are a member'}
            </Badge>
          </div>
          {conversation.description ? (
            <p className="mt-3 text-left text-[12px] leading-relaxed text-mist-300">
              {conversation.description}
            </p>
          ) : null}
        </div>

        {eventForThisGroup ? (
          <div className="border-b border-brand-400/10 bg-brand-500/[0.06] px-4 py-2 text-[11px] text-brand-200">
            {eventForThisGroup.message}
          </div>
        ) : null}

        {isAdmin ? (
          <section className="border-b border-white/[0.06] px-4 py-4" aria-label="Edit group">
            <h4 className="text-[11px] font-semibold uppercase tracking-wider text-mist-500">
              Edit group
            </h4>
            <div className="mt-2 space-y-2">
              <input
                value={title}
                onChange={(event) => setTitle(event.target.value)}
                maxLength={120}
                aria-label="Group name"
                className="h-9 w-full rounded-lg border border-white/[0.08] bg-ink-850 px-2.5 text-[12.5px] text-mist-100 focus:border-brand-400/50 focus:outline-none"
              />
              <textarea
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                maxLength={500}
                rows={2}
                aria-label="Group description"
                placeholder="Description"
                className="scrollbar-slim w-full resize-none rounded-lg border border-white/[0.08] bg-ink-850 px-2.5 py-2 text-[12px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none"
              />
              <input
                value={avatarUrl}
                onChange={(event) => setAvatarUrl(event.target.value)}
                aria-label="Group image URL"
                placeholder="Group image URL"
                className="h-9 w-full rounded-lg border border-white/[0.08] bg-ink-850 px-2.5 text-[12px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none"
              />
              <button
                type="button"
                disabled={updateGroup.isPending || title.trim().length === 0}
                onClick={() => updateGroup.mutate()}
                className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-brand-500/15 px-3 py-2 text-[11.5px] font-medium text-brand-300 transition-colors hover:bg-brand-500/25 disabled:opacity-50"
              >
                {updateGroup.isPending ? (
                  <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                ) : (
                  <Save className="h-3.5 w-3.5" aria-hidden="true" />
                )}
                Save changes
              </button>
            </div>
          </section>
        ) : null}

        <section className="border-b border-white/[0.06] px-3 py-4" aria-label="Group members">
          <div className="flex items-center justify-between px-2">
            <h4 className="text-[11px] font-semibold uppercase tracking-wider text-mist-500">
              Members · {members.length}
            </h4>
            {isAdmin ? (
              <button
                type="button"
                onClick={() => setAddOpen(true)}
                className="inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-[10.5px] font-medium text-brand-300 hover:bg-brand-500/10"
              >
                <UserPlus className="h-3 w-3" aria-hidden="true" />
                Add
              </button>
            ) : null}
          </div>

          {membersQuery.isPending && members.length === 0 ? (
            <p className="flex items-center justify-center gap-2 px-2 py-5 text-[11px] text-mist-500">
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" /> Loading members…
            </p>
          ) : (
            <ul className="mt-2 space-y-0.5">
              {members.map((member) => {
                const memberIsAdmin = member.role === 'ADMIN' || member.role === 'OWNER';
                const isMe = member.id === currentUserId;
                return (
                  <li
                    key={member.id}
                    className="rounded-lg px-2 py-1.5 hover:bg-white/[0.03]"
                  >
                    <div className="flex items-center gap-2.5">
                      <ProfileAvatar
                        name={member.displayName}
                        src={member.avatarUrl}
                        size="sm"
                      />
                      <div className="min-w-0 flex-1">
                        <p className="flex items-center gap-1.5 truncate text-[12px] font-medium text-mist-200">
                          {isMe ? 'You' : member.displayName}
                          {memberIsAdmin ? (
                            <ShieldCheck
                              className="h-3 w-3 shrink-0 text-brand-300"
                              aria-label="Admin"
                            />
                          ) : null}
                        </p>
                        <p className="truncate text-[10px] text-mist-500">@{member.username}</p>
                      </div>

                      {isAdmin && !isMe ? (
                        <div className="flex shrink-0 items-center gap-0.5">
                          <button
                            type="button"
                            title={memberIsAdmin ? 'Change to member' : 'Promote to admin'}
                            aria-label={memberIsAdmin ? 'Demote to member' : 'Promote to admin'}
                            disabled={changeRole.isPending}
                            onClick={() =>
                              changeRole.mutate({
                                userId: member.id,
                                role: memberIsAdmin ? 'MEMBER' : 'ADMIN',
                              })
                            }
                            className="flex h-6 w-6 items-center justify-center rounded text-mist-500 hover:bg-white/[0.06] hover:text-mist-200 disabled:opacity-50"
                          >
                            {memberIsAdmin ? (
                              <ShieldOff className="h-3.5 w-3.5" />
                            ) : (
                              <Shield className="h-3.5 w-3.5" />
                            )}
                          </button>
                          <button
                            type="button"
                            title="Remove member"
                            aria-label={`Remove ${member.displayName}`}
                            disabled={removeMember.isPending}
                            onClick={() =>
                              removeTarget === member.id
                                ? removeMember.mutate(member.id)
                                : setRemoveTarget(member.id)
                            }
                            onBlur={() => setRemoveTarget(null)}
                            className={cn(
                              'flex h-6 items-center justify-center rounded px-1 text-[9.5px]',
                              removeTarget === member.id
                                ? 'bg-danger-400/15 text-danger-400'
                                : 'text-mist-500 hover:bg-white/[0.06] hover:text-danger-400',
                            )}
                          >
                            {removeTarget === member.id ? (
                              'Confirm'
                            ) : (
                              <UserMinus className="h-3.5 w-3.5" />
                            )}
                          </button>
                        </div>
                      ) : null}
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </section>

        <section className="px-4 py-4">
          <div className="flex items-start gap-2 rounded-xl border border-white/[0.06] bg-white/[0.02] p-3">
            <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-online-400" aria-hidden="true" />
            <p className="text-[10.5px] leading-relaxed text-mist-500">
              Only admins can update details or manage members. Removed members lose access to
              future messages immediately; their earlier history remains bounded.
            </p>
          </div>

          {confirmLeave ? (
            <div className="mt-2 flex gap-1.5">
              <button
                type="button"
                disabled={leaveGroup.isPending}
                onClick={() => leaveGroup.mutate()}
                className="flex-1 rounded-lg bg-danger-400/15 px-2 py-2 text-[11px] font-medium text-danger-400 hover:bg-danger-400/25 disabled:opacity-50"
              >
                {leaveGroup.isPending ? 'Leaving…' : 'Confirm leave'}
              </button>
              <button
                type="button"
                onClick={() => setConfirmLeave(false)}
                className="rounded-lg border border-white/10 px-2 py-2 text-[11px] text-mist-300"
              >
                Cancel
              </button>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => setConfirmLeave(true)}
              disabled={isAdmin && adminCount <= 1}
              title={
                isAdmin && adminCount <= 1
                  ? 'Promote another admin before leaving'
                  : 'Leave this group'
              }
              className="mt-2 flex w-full items-center gap-2 rounded-xl px-3 py-2.5 text-[11.5px] font-medium text-danger-400 transition-colors hover:bg-danger-400/10 disabled:cursor-not-allowed disabled:opacity-40"
            >
              <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
              Leave group
            </button>
          )}
        </section>
      </div>

      {addOpen ? (
        <AddMembersDialog
          conversationId={conversation.id}
          existingIds={new Set(members.map((member) => member.id))}
          onClose={() => setAddOpen(false)}
          onAdded={async () => {
            setAddOpen(false);
            await refresh();
            toast({ title: 'Members added', tone: 'success' });
          }}
        />
      ) : null}
    </aside>
  );
}

interface AddMembersDialogProps {
  conversationId: string;
  existingIds: Set<string>;
  onClose: () => void;
  onAdded: () => Promise<void>;
}

function AddMembersDialog({
  conversationId,
  existingIds,
  onClose,
  onAdded,
}: AddMembersDialogProps) {
  const [query, setQuery] = useState('');
  const [debounced, setDebounced] = useState('');
  const [selected, setSelected] = useState<Set<string>>(new Set());

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(query.trim()), 250);
    return () => clearTimeout(timer);
  }, [query]);

  const search = useQuery({
    queryKey: ['user-search', debounced],
    queryFn: ({ signal }) => searchUsers(debounced, signal),
    enabled: debounced.length >= 2,
  });

  const addMembers = useMutation({
    mutationFn: () => addGroupMembersRequest(conversationId, [...selected]),
    onSuccess: () => void onAdded(),
  });

  const candidates = useMemo(
    () =>
      (search.data ?? []).filter(
        (person) => !existingIds.has(person.id) && !selected.has(person.id),
      ),
    [search.data, existingIds, selected],
  );

  async function handleAdd() {
    try {
      await addMembers.mutateAsync();
    } catch {
      // The mutation error is rendered below.
    }
  }

  return (
    <div className="fixed inset-0 z-[95] flex items-start justify-center p-4 pt-[10vh]">
      <button
        type="button"
        className="absolute inset-0 bg-ink-950/70 backdrop-blur-sm"
        onClick={onClose}
        aria-label="Close add members dialog"
      />
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="add-members-title"
        className="relative flex max-h-[70vh] w-full max-w-md flex-col overflow-hidden rounded-2xl border border-white/[0.08] bg-ink-900 shadow-card"
      >
        <header className="flex items-center justify-between border-b border-white/[0.06] px-4 py-3">
          <h2 id="add-members-title" className="text-sm font-semibold text-white">
            Add members
          </h2>
          <IconButton label="Close" onClick={onClose}>
            <X className="h-[18px] w-[18px]" />
          </IconButton>
        </header>

        <div className="border-b border-white/[0.06] px-4 py-3">
          <div className="relative">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-mist-500"
              aria-hidden="true"
            />
            <input
              autoFocus
              type="search"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Search people"
              aria-label="Search people to add"
              className="h-9 w-full rounded-lg border border-white/[0.08] bg-ink-850 pl-9 pr-3 text-[12.5px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none"
            />
          </div>
        </div>

        <div className="scrollbar-slim min-h-[140px] flex-1 overflow-y-auto p-2">
          {debounced.length < 2 ? (
            <p className="px-3 py-8 text-center text-[11px] text-mist-500">
              Type at least 2 characters.
            </p>
          ) : search.isPending ? (
            <p className="flex items-center justify-center gap-2 px-3 py-8 text-[11px] text-mist-400">
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" /> Searching…
            </p>
          ) : candidates.length === 0 ? (
            <p className="px-3 py-8 text-center text-[11px] text-mist-500">
              No available people found.
            </p>
          ) : (
            <ul className="space-y-0.5">
              {candidates.map((person) => {
                const checked = selected.has(person.id);
                return (
                  <li key={person.id}>
                    <button
                      type="button"
                      onClick={() =>
                        setSelected((current) => {
                          const next = new Set(current);
                          if (next.has(person.id)) next.delete(person.id);
                          else next.add(person.id);
                          return next;
                        })
                      }
                      aria-pressed={checked}
                      className={cn(
                        'flex w-full items-center gap-2.5 rounded-lg px-2 py-2 text-left',
                        checked ? 'bg-brand-500/10' : 'hover:bg-white/[0.04]',
                      )}
                    >
                      <ProfileAvatar name={person.displayName} src={person.avatarUrl} size="sm" />
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-[12px] text-mist-100">
                          {person.displayName}
                        </span>
                        <span className="block truncate text-[10px] text-mist-500">
                          @{person.username}
                        </span>
                      </span>
                      <span
                        className={cn(
                          'flex h-5 w-5 items-center justify-center rounded-full border',
                          checked
                            ? 'border-brand-400/40 bg-brand-500 text-white'
                            : 'border-white/10 text-mist-600',
                        )}
                      >
                        {checked ? <Check className="h-3 w-3" /> : null}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        {addMembers.isError ? (
          <p className="border-t border-white/[0.06] px-4 py-2 text-[11px] text-danger-400">
            {addMembers.error instanceof ApiError
              ? addMembers.error.detail
              : 'Could not add members.'}
          </p>
        ) : null}

        <footer className="flex items-center justify-between gap-2 border-t border-white/[0.06] px-4 py-3">
          <span className="text-[10.5px] text-mist-500">{selected.size} selected</span>
          <button
            type="button"
            disabled={selected.size === 0 || addMembers.isPending}
            onClick={() => void handleAdd()}
            className="inline-flex items-center gap-1.5 rounded-lg bg-brand-500/15 px-3 py-1.5 text-[11.5px] font-medium text-brand-300 hover:bg-brand-500/25 disabled:opacity-50"
          >
            {addMembers.isPending ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
            ) : (
              <UserPlus className="h-3.5 w-3.5" aria-hidden="true" />
            )}
            Add selected
          </button>
        </footer>
      </div>
    </div>
  );
}
