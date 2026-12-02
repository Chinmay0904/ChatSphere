import { cn, initialsOf } from '@/lib/utils';
import type { Presence } from '@/types';

const sizeClasses = {
  xs: 'h-6 w-6 text-[9px]',
  sm: 'h-8 w-8 text-[11px]',
  md: 'h-10 w-10 text-xs',
  lg: 'h-12 w-12 text-sm',
  xl: 'h-16 w-16 text-lg',
  '2xl': 'h-20 w-20 text-2xl',
} as const;

const statusSize = {
  xs: 'h-1.5 w-1.5 border',
  sm: 'h-2 w-2 border',
  md: 'h-2.5 w-2.5 border-2',
  lg: 'h-3 w-3 border-2',
  xl: 'h-3.5 w-3.5 border-2',
  '2xl': 'h-4 w-4 border-2',
} as const;

const presenceColor: Record<Presence, string> = {
  online: 'bg-online-400',
  away: 'bg-warning-400',
  offline: 'bg-mist-500',
};

interface ProfileAvatarProps {
  name: string;
  gradient?: string;
  presence?: Presence;
  size?: keyof typeof sizeClasses;
  className?: string;
  statusClassName?: string;
  showPresence?: boolean;
  /** Public image reference from the profile; falls back to generated initials. */
  src?: string | null;
}

export function ProfileAvatar({
  name,
  gradient = 'from-brand-500 to-accent-500',
  presence = 'offline',
  size = 'md',
  className,
  statusClassName,
  showPresence = false,
  src,
}: ProfileAvatarProps) {
  return (
    <span className={cn('relative inline-flex shrink-0', className)}>
      {src ? (
        <img
          src={src}
          alt=""
          className={cn('rounded-full object-cover ring-1 ring-white/10', sizeClasses[size])}
        />
      ) : (
        <span
          aria-hidden="true"
          className={cn(
            'flex items-center justify-center rounded-full bg-gradient-to-br font-semibold tracking-wide text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.18)] ring-1 ring-white/10',
            gradient,
            sizeClasses[size],
          )}
        >
          {initialsOf(name)}
        </span>
      )}
      {showPresence ? (
        <span
          title={presence === 'online' ? 'Online' : presence === 'away' ? 'Away' : 'Offline'}
          className={cn(
            'absolute -bottom-0.5 -right-0.5 rounded-full border-ink-950',
            presenceColor[presence],
            statusSize[size],
            statusClassName,
          )}
        >
          <span className="sr-only">{presence}</span>
        </span>
      ) : null}
    </span>
  );
}
