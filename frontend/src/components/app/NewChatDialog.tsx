import { useEffect, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Loader2, Search, UserRoundX, X } from 'lucide-react';
import { ApiError } from '@/lib/api/client';
import { createDirectConversation } from '@/lib/api/conversations';
import { searchUsers } from '@/lib/api/auth';
import { queryClient } from '@/lib/queryClient';
import { cn } from '@/lib/utils';
import { IconButton } from '@/components/ui/IconButton';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';

interface NewChatDialogProps {
  onClose: () => void;
  onCreated: (conversationId: string) => void;
}

/** Search registered users and open (or reuse) the direct conversation with the selection. */
export function NewChatDialog({ onClose, onCreated }: NewChatDialogProps) {
  const [query, setQuery] = useState('');
  const [debounced, setDebounced] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(query.trim()), 250);
    return () => clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [onClose]);

  const search = useQuery({
    queryKey: ['user-search', debounced],
    queryFn: ({ signal }) => searchUsers(debounced, signal),
    enabled: debounced.length >= 2,
  });

  const createConversation = useMutation({
    mutationFn: (userId: string) => createDirectConversation(userId),
    onSuccess: (conversation) => {
      void queryClient.invalidateQueries({ queryKey: ['conversations'] });
      onCreated(conversation.id);
      onClose();
    },
  });

  const results = search.data ?? [];
  const tooShort = debounced.length < 2;
  const noResults = !tooShort && search.isSuccess && results.length === 0;

  return (
    <div className="fixed inset-0 z-[90] flex items-start justify-center p-4 pt-[12vh] sm:items-center sm:pt-4">
      <button
        type="button"
        className="absolute inset-0 bg-ink-950/70 backdrop-blur-sm"
        onClick={onClose}
        aria-label="Close new chat dialog"
      />

      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="new-chat-title"
        className="relative flex max-h-[70vh] w-full max-w-md flex-col overflow-hidden rounded-2xl border border-white/[0.08] bg-ink-900 shadow-card"
      >
        <header className="flex items-center justify-between border-b border-white/[0.06] px-4 py-3">
          <h2 id="new-chat-title" className="text-sm font-semibold text-white">
            New chat
          </h2>
          <IconButton label="Close new chat" onClick={onClose}>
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
              placeholder="Search by name or username"
              aria-label="Search people"
              className="h-10 w-full rounded-xl border border-white/[0.08] bg-ink-850 pl-9 pr-3 text-[13px] text-mist-100 placeholder:text-mist-500 focus:border-brand-400/50 focus:outline-none focus:ring-2 focus:ring-brand-500/10 [&::-webkit-search-cancel-button]:hidden"
            />
          </div>
          <p className="mt-2 text-[10.5px] text-mist-500">
            Only registered accounts appear here. Starting a chat reuses the existing thread.
          </p>
        </div>

        <div className="scrollbar-slim min-h-0 flex-1 overflow-y-auto p-2">
          {tooShort ? (
            <p className="px-3 py-8 text-center text-xs text-mist-500">
              Type at least 2 characters to search.
            </p>
          ) : search.isPending ? (
            <div className="flex items-center justify-center gap-2 px-3 py-8 text-xs text-mist-400">
              <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              Searching people…
            </div>
          ) : search.isError ? (
            <div className="px-3 py-8 text-center">
              <p className="text-xs text-danger-400">Could not search people right now.</p>
              <button
                type="button"
                onClick={() => void search.refetch()}
                className="mt-3 rounded-lg border border-white/10 bg-white/[0.04] px-3 py-1.5 text-xs font-medium text-mist-200 hover:bg-white/[0.08]"
              >
                Try again
              </button>
            </div>
          ) : noResults ? (
            <div className="flex flex-col items-center px-3 py-8 text-center">
              <UserRoundX className="h-6 w-6 text-mist-500" aria-hidden="true" />
              <p className="mt-2 text-xs font-medium text-mist-200">No user found</p>
              <p className="mt-1 text-[11px] text-mist-500">
                Nobody matches “{debounced}”. Try a different name or username.
              </p>
            </div>
          ) : (
            <ul className="space-y-0.5" aria-label="People">
              {results.map((person) => (
                <li key={person.id}>
                  <button
                    type="button"
                    disabled={createConversation.isPending}
                    onClick={() => createConversation.mutate(person.id)}
                    className={cn(
                      'flex w-full items-center gap-3 rounded-xl px-2.5 py-2.5 text-left transition-colors',
                      'hover:bg-white/[0.05] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/70',
                      'disabled:cursor-wait disabled:opacity-60',
                    )}
                  >
                    <ProfileAvatar
                      name={person.displayName}
                      src={person.avatarUrl}
                      size="md"
                    />
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-[13px] font-medium text-mist-100">
                        {person.displayName}
                      </span>
                      <span className="block truncate text-[11px] text-mist-500">
                        @{person.username}
                      </span>
                    </span>
                    {createConversation.isPending &&
                    createConversation.variables === person.id ? (
                      <Loader2 className="h-4 w-4 animate-spin text-brand-300" aria-hidden="true" />
                    ) : null}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>

        {createConversation.isError ? (
          <p className="border-t border-white/[0.06] px-4 py-3 text-xs text-danger-400" role="alert">
            {createConversation.error instanceof ApiError
              ? createConversation.error.detail
              : 'Could not start that conversation. Try again.'}
          </p>
        ) : null}
      </div>
    </div>
  );
}
