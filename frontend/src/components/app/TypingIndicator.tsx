import { useRealtimeStore } from '@/stores/useRealtimeStore';

interface TypingIndicatorProps {
  conversationId: string;
  isGroup: boolean;
}

const NO_TYPING: Array<{ userId: string; displayName: string; expiresAt: number }> = [];

export function TypingIndicator({ conversationId, isGroup }: TypingIndicatorProps) {
  const typing = useRealtimeStore((state) => state.typing[conversationId] ?? NO_TYPING);

  if (typing.length === 0) return null;

  const names = typing.map((person) => person.displayName);
  const label = isGroup
    ? `${names.slice(0, 2).join(', ')}${names.length > 2 ? ` +${names.length - 2}` : ''} ${
        names.length === 1 ? 'is' : 'are'
      } typing`
    : `${names[0] ?? 'Someone'} is typing`;

  return (
    <div
      className="flex shrink-0 items-center gap-1.5 bg-ink-900/85 px-4 pb-0.5 pt-1.5 text-[10.5px] text-mist-500 sm:px-5"
      role="status"
      aria-live="polite"
    >
      <span className="flex items-center gap-0.5" aria-hidden="true">
        {[0, 1, 2].map((index) => (
          <span
            key={index}
            className="h-1 w-1 animate-bounce rounded-full bg-brand-300"
            style={{ animationDelay: `${index * 120}ms`, animationDuration: '900ms' }}
          />
        ))}
      </span>
      <span className="truncate">{label}…</span>
    </div>
  );
}
