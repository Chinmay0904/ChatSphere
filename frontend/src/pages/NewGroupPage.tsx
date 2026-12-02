import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { ArrowLeft, Check, Loader2, Plus, Search, UsersRound, X } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { AppSidebar } from '@/components/app/AppSidebar';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { ApiError } from '@/lib/api/client';
import { searchUsers } from '@/lib/api/auth';
import { createGroupRequest } from '@/lib/api/groups';
import { queryClient } from '@/lib/queryClient';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import type { DirectoryUser } from '@/types';

export function NewGroupPage() {
  const navigate = useNavigate();
  const currentUser = useAuthStore((state) => state.user);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [avatarUrl, setAvatarUrl] = useState('');
  const [query, setQuery] = useState('');
  const [debounced, setDebounced] = useState('');
  const [selected, setSelected] = useState<Record<string, DirectoryUser>>({});

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(query.trim()), 250);
    return () => clearTimeout(timer);
  }, [query]);

  const search = useQuery({
    queryKey: ['user-search', debounced],
    queryFn: ({ signal }) => searchUsers(debounced, signal),
    enabled: debounced.length >= 2,
  });

  const selectedMembers = useMemo(() => Object.values(selected), [selected]);
  const canCreate = title.trim().length > 0 && selectedMembers.length >= 1;

  const createGroup = useMutation({
    mutationFn: () =>
      createGroupRequest({
        title: title.trim(),
        description: description.trim() || undefined,
        avatarUrl: avatarUrl.trim() || undefined,
        memberIds: selectedMembers.map((member) => member.id),
      }),
    onSuccess: (conversation) => {
      void queryClient.invalidateQueries({ queryKey: ['conversations'] });
      navigate(`/app?conversation=${encodeURIComponent(conversation.id)}`, { replace: true });
    },
  });

  function toggleMember(person: DirectoryUser) {
    setSelected((current) => {
      if (current[person.id]) {
        const next = { ...current };
        delete next[person.id];
        return next;
      }
      return { ...current, [person.id]: person };
    });
  }

  const results = (search.data ?? []).filter((person) => person.id !== currentUser?.id);
  const tooShort = debounced.length < 2;
  const errorDetail =
    createGroup.error instanceof ApiError
      ? createGroup.error.detail
      : createGroup.isError
        ? 'Could not create the group. Try again.'
        : null;

  return (
    <div className="flex h-dvh overflow-hidden bg-ink-950">
      <AppSidebar className="hidden md:flex" />

      <main className="scrollbar-slim min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 sm:px-8 sm:py-10">
          <button
            type="button"
            onClick={() => navigate('/app')}
            className="inline-flex items-center gap-1.5 rounded-lg px-1 py-1 text-[12px] text-mist-400 transition-colors hover:text-mist-100"
          >
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to chats
          </button>

          <div className="mt-5 flex items-start gap-3">
            <span className="flex h-11 w-11 items-center justify-center rounded-2xl border border-brand-400/20 bg-brand-500/10 text-brand-300">
              <UsersRound className="h-5 w-5" aria-hidden="true" />
            </span>
            <div>
              <h1 className="font-display text-2xl font-semibold tracking-tight text-white">
                Create a group
              </h1>
              <p className="mt-1 text-sm text-mist-400">
                You become the first admin. Add at least one other person.
              </p>
            </div>
          </div>

          <div className="mt-7 grid gap-6 lg:grid-cols-[1fr_300px]">
            <section className="space-y-4" aria-label="Group details">
              <label className="block">
                <span className="mb-1.5 block text-[11.5px] font-medium text-mist-300">
                  Group name <span className="text-danger-400">*</span>
                </span>
                <input
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                  maxLength={120}
                  placeholder="e.g. Weekend hiking"
                  className="h-11 w-full rounded-xl border border-white/[0.08] bg-ink-850 px-3 text-[13px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10"
                />
                <span className="mt-1 block text-right text-[10px] text-mist-600">
                  {title.trim().length}/120
                </span>
              </label>

              <label className="block">
                <span className="mb-1.5 block text-[11.5px] font-medium text-mist-300">
                  Description
                </span>
                <textarea
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                  maxLength={500}
                  rows={3}
                  placeholder="What is this group for?"
                  className="scrollbar-slim w-full resize-none rounded-xl border border-white/[0.08] bg-ink-850 px-3 py-2.5 text-[13px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10"
                />
              </label>

              <label className="block">
                <span className="mb-1.5 block text-[11.5px] font-medium text-mist-300">
                  Group image URL
                </span>
                <input
                  value={avatarUrl}
                  onChange={(event) => setAvatarUrl(event.target.value)}
                  placeholder="https://…"
                  className="h-10 w-full rounded-xl border border-white/[0.08] bg-ink-850 px-3 text-[12.5px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10"
                />
              </label>

              <div className="rounded-xl border border-white/[0.07] bg-white/[0.02] p-3">
                <div className="flex items-center justify-between gap-2">
                  <p className="text-[11.5px] font-medium text-mist-200">
                    Selected members · {selectedMembers.length}
                  </p>
                  {selectedMembers.length > 0 ? (
                    <button
                      type="button"
                      onClick={() => setSelected({})}
                      className="text-[10.5px] text-mist-500 hover:text-mist-200"
                    >
                      Clear
                    </button>
                  ) : null}
                </div>

                {selectedMembers.length === 0 ? (
                  <p className="mt-2 text-[11px] text-mist-500">
                    Search below and select the people to include.
                  </p>
                ) : (
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {selectedMembers.map((member) => (
                      <span
                        key={member.id}
                        className="inline-flex items-center gap-1.5 rounded-full border border-brand-400/20 bg-brand-500/10 py-1 pl-1.5 pr-1 text-[11px] text-brand-200"
                      >
                        <ProfileAvatar name={member.displayName} src={member.avatarUrl} size="xs" />
                        {member.displayName}
                        <button
                          type="button"
                          onClick={() => toggleMember(member)}
                          aria-label={`Remove ${member.displayName}`}
                          className="flex h-4 w-4 items-center justify-center rounded-full text-brand-300 hover:bg-white/10"
                        >
                          <X className="h-3 w-3" />
                        </button>
                      </span>
                    ))}
                  </div>
                )}
              </div>
            </section>

            <aside className="rounded-2xl border border-white/[0.07] bg-ink-900 p-3" aria-label="Add members">
              <div className="relative">
                <Search
                  className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-mist-500"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                  placeholder="Search people"
                  aria-label="Search people to add"
                  className="h-9 w-full rounded-lg border border-white/[0.07] bg-ink-850 pl-9 pr-3 text-[12px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10 [&::-webkit-search-cancel-button]:hidden"
                />
              </div>

              <div className="mt-2 max-h-[360px] min-h-[140px] overflow-y-auto scrollbar-slim">
                {tooShort ? (
                  <p className="px-2 py-6 text-center text-[11px] text-mist-500">
                    Type at least 2 characters.
                  </p>
                ) : search.isPending ? (
                  <p className="flex items-center justify-center gap-2 px-2 py-6 text-[11px] text-mist-400">
                    <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" /> Searching…
                  </p>
                ) : search.isError ? (
                  <p className="px-2 py-6 text-center text-[11px] text-danger-400">
                    Search failed. Try again.
                  </p>
                ) : results.length === 0 ? (
                  <p className="px-2 py-6 text-center text-[11px] text-mist-500">No people found.</p>
                ) : (
                  <ul className="space-y-0.5">
                    {results.map((person) => {
                      const isSelected = Boolean(selected[person.id]);
                      return (
                        <li key={person.id}>
                          <button
                            type="button"
                            onClick={() => toggleMember(person)}
                            aria-pressed={isSelected}
                            className={cn(
                              'flex w-full items-center gap-2.5 rounded-lg px-2 py-2 text-left transition-colors',
                              isSelected ? 'bg-brand-500/10' : 'hover:bg-white/[0.04]',
                            )}
                          >
                            <ProfileAvatar name={person.displayName} src={person.avatarUrl} size="sm" />
                            <span className="min-w-0 flex-1">
                              <span className="block truncate text-[12px] font-medium text-mist-100">
                                {person.displayName}
                              </span>
                              <span className="block truncate text-[10px] text-mist-500">
                                @{person.username}
                              </span>
                            </span>
                            <span
                              className={cn(
                                'flex h-5 w-5 items-center justify-center rounded-full border',
                                isSelected
                                  ? 'border-brand-400/40 bg-brand-500 text-white'
                                  : 'border-white/10 text-mist-600',
                              )}
                            >
                              {isSelected ? (
                                <Check className="h-3 w-3" aria-hidden="true" />
                              ) : (
                                <Plus className="h-3 w-3" aria-hidden="true" />
                              )}
                            </span>
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
            </aside>
          </div>

          {errorDetail ? (
            <p className="mt-4 rounded-lg border border-danger-400/20 bg-danger-400/[0.06] px-3 py-2 text-xs text-danger-400" role="alert">
              {errorDetail}
            </p>
          ) : null}

          <div className="mt-6 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={() => navigate('/app')}
              className="rounded-xl border border-white/10 px-4 py-2 text-[12.5px] font-medium text-mist-300 hover:bg-white/[0.04]"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={!canCreate || createGroup.isPending}
              onClick={() => createGroup.mutate()}
              className={cn(
                'inline-flex items-center gap-2 rounded-xl px-4 py-2 text-[12.5px] font-semibold transition-colors',
                canCreate && !createGroup.isPending
                  ? 'bg-gradient-to-br from-brand-500 to-brand-600 text-white hover:from-brand-400 hover:to-brand-500'
                  : 'cursor-not-allowed bg-white/[0.05] text-mist-600',
              )}
            >
              {createGroup.isPending ? (
                <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
              ) : (
                <UsersRound className="h-3.5 w-3.5" aria-hidden="true" />
              )}
              {createGroup.isPending ? 'Creating…' : 'Create group'}
            </button>
          </div>
        </div>
      </main>
    </div>
  );
}
