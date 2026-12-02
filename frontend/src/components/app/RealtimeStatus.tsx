import { cn } from '@/lib/utils';
import { useRealtimeStore } from '@/stores/useRealtimeStore';

/** Footer status: a quiet live dot when healthy, an explicit warning otherwise. */
export function RealtimeStatus() {
  const status = useRealtimeStore((state) => state.status);

  const connected = status === 'CONNECTED';
  const failed = status === 'FAILED';

  return (
    <p className="flex items-center gap-1.5 text-[10.5px] leading-relaxed text-mist-500">
      <span
        className={cn(
          'h-1.5 w-1.5 rounded-full',
          connected ? 'bg-online-400' : failed ? 'bg-danger-400' : 'animate-pulse bg-warning-400',
        )}
        aria-hidden="true"
      />
      {connected
        ? 'Live · messages sync instantly'
        : failed
          ? 'Realtime unavailable · retrying'
          : 'Connecting to realtime…'}
    </p>
  );
}
