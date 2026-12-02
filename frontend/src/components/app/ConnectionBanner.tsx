import { Loader2, RefreshCw, WifiOff } from 'lucide-react';
import { cn } from '@/lib/utils';
import { useRealtimeStore } from '@/stores/useRealtimeStore';

/** A thin strip above the thread. Connected is deliberately silent; failures are actionable. */
export function ConnectionBanner() {
  const status = useRealtimeStore((state) => state.status);
  const attempt = useRealtimeStore((state) => state.attempt);
  const retryNow = useRealtimeStore((state) => state.retryNow);

  if (status === 'CONNECTED') return null;

  const failed = status === 'FAILED';
  const connecting = status === 'CONNECTING';

  return (
    <div
      role="status"
      aria-live="polite"
      className={cn(
        'flex shrink-0 items-center justify-center gap-2 border-b px-3 py-1.5 text-[11px] font-medium',
        failed
          ? 'border-danger-400/20 bg-danger-400/[0.08] text-danger-400'
          : 'border-warning-400/20 bg-warning-400/[0.06] text-warning-400',
      )}
    >
      {failed ? (
        <WifiOff className="h-3.5 w-3.5" aria-hidden="true" />
      ) : (
        <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
      )}

      <span>
        {failed
          ? 'Realtime connection failed. Messages will sync when you reconnect.'
          : connecting
            ? 'Connecting to realtime…'
            : `Reconnecting…${attempt > 0 ? ` attempt ${attempt}` : ''}`}
      </span>

      {failed ? (
        <button
          type="button"
          onClick={retryNow}
          className="ml-1 inline-flex items-center gap-1 rounded px-1.5 py-0.5 underline decoration-dotted underline-offset-2 hover:bg-white/[0.06]"
        >
          <RefreshCw className="h-3 w-3" aria-hidden="true" />
          Retry now
        </button>
      ) : null}
    </div>
  );
}
