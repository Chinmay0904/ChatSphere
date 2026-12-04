import { useEffect, useRef, useState } from 'react';
import { Loader2, Search, X } from 'lucide-react';
import { IconButton } from '@/components/ui/IconButton';
import { formatRelative } from '@/lib/utils';
import { useChatStore } from '@/stores/useChatStore';

interface ConversationSearchPanelProps {
  conversationId: string;
  onClose: () => void;
}

export function ConversationSearchPanel({ conversationId, onClose }: ConversationSearchPanelProps) {
  const [query, setQuery] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);

  const searching = useChatStore((state) => state.searching);
  const searchResults = useChatStore((state) => state.searchResults);
  const startSearch = useChatStore((state) => state.startSearch);
  const clearSearch = useChatStore((state) => state.clearSearch);

  useEffect(() => {
    inputRef.current?.focus();
    return () => clearSearch();
  }, [clearSearch]);

  useEffect(() => {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      clearSearch();
      return undefined;
    }

    const timer = window.setTimeout(() => {
      void startSearch(conversationId, trimmed);
    }, 250);

    return () => window.clearTimeout(timer);
  }, [query, conversationId, startSearch, clearSearch]);

  function jumpTo(messageId: string) {
    onClose();
    requestAnimationFrame(() => {
      document
        .getElementById(`message-${messageId}`)
        ?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    });
  }

  return (
    <div className="shrink-0 border-b border-white/[0.06] bg-ink-900/95 px-3 py-2 backdrop-blur sm:px-5">
      <div className="mx-auto max-w-3xl">
        <div className="flex items-center gap-2">
          <div className="flex flex-1 items-center gap-2 rounded-xl border border-white/[0.08] bg-ink-850 px-3 py-1.5 focus-within:border-brand-400/40">
            <Search className="h-3.5 w-3.5 shrink-0 text-mist-500" aria-hidden="true" />
            <input
              ref={inputRef}
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Escape') onClose();
              }}
              placeholder="Search this conversation…"
              aria-label="Search this conversation"
              className="w-full bg-transparent text-[13px] text-mist-100 placeholder:text-mist-500 focus:outline-none"
            />
            {searching ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin text-mist-500" aria-hidden="true" />
            ) : null}
          </div>
          <IconButton label="Close search" onClick={onClose}>
            <X className="h-[17px] w-[17px]" />
          </IconButton>
        </div>

        {query.trim().length >= 2 ? (
          <div className="mt-2 max-h-56 overflow-y-auto scrollbar-slim rounded-xl border border-white/[0.06] bg-ink-850/60">
            {!searching && searchResults.length === 0 ? (
              <p className="px-3 py-4 text-center text-[11.5px] text-mist-500">
                No messages match “{query.trim()}”.
              </p>
            ) : null}

            <ul className="divide-y divide-white/[0.04]">
              {searchResults.map((message) => (
                <li key={message.id}>
                  <button
                    type="button"
                    onClick={() => jumpTo(message.id)}
                    className="flex w-full flex-col gap-0.5 px-3 py-2 text-left transition-colors hover:bg-white/[0.04]"
                  >
                    <span className="flex items-center justify-between gap-2 text-[10.5px] text-mist-500">
                      <span>{message.sender?.displayName ?? 'Unknown'}</span>
                      <time dateTime={message.createdAt}>{formatRelative(message.createdAt)}</time>
                    </span>
                    <span className="line-clamp-2 text-[12px] text-mist-200">
                      {message.content ?? 'Attachment'}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        ) : null}
      </div>
    </div>
  );
}
