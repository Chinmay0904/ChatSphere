import { useId } from 'react';
import { Link } from 'react-router-dom';
import { cn } from '@/lib/utils';

interface LogoProps {
  size?: number;
  withWordmark?: boolean;
  className?: string;
  wordmarkClassName?: string;
  to?: string;
}

export function LogoMark({ size = 32, className }: { size?: number; className?: string }) {
  const gradientId = `cs-mark-${useId().replace(/:/g, '')}`;

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 32 32"
      fill="none"
      aria-hidden="true"
      className={cn('shrink-0', className)}
    >
      <defs>
        <linearGradient id={gradientId} x1="4" y1="2" x2="28" y2="30" gradientUnits="userSpaceOnUse">
          <stop stopColor="#9A8CFF" />
          <stop offset="0.55" stopColor="#7C6CF7" />
          <stop offset="1" stopColor="#1CC3E0" />
        </linearGradient>
      </defs>
      <rect x="1" y="1" width="30" height="30" rx="9" fill={`url(#${gradientId})`} />
      <path
        d="M9.4 11.2c0-1.2 1-2.2 2.2-2.2h8.8c1.2 0 2.2 1 2.2 2.2v6.1c0 1.2-1 2.2-2.2 2.2h-4.6l-3.4 2.6c-.5.4-1.2 0-1.2-.6v-2.1c-.6-.2-1.8-.8-1.8-2.1v-6.1Z"
        fill="#0A1120"
        fillOpacity="0.92"
      />
      <circle cx="16" cy="14.2" r="1.35" fill="#7AE8FB" />
      <circle cx="12.4" cy="14.2" r="0.95" fill="#fff" fillOpacity="0.75" />
      <circle cx="19.6" cy="14.2" r="0.95" fill="#fff" fillOpacity="0.75" />
    </svg>
  );
}

export function Logo({
  size = 32,
  withWordmark = true,
  className,
  wordmarkClassName,
  to,
}: LogoProps) {
  const content = (
    <>
      <LogoMark size={size} />
      {withWordmark ? (
        <span
          className={cn(
            'font-display text-[1.05rem] font-semibold tracking-tight text-white',
            wordmarkClassName,
          )}
        >
          Chat<span className="text-gradient">Sphere</span>
        </span>
      ) : null}
    </>
  );

  const classes = cn('inline-flex items-center gap-2.5', className);

  if (to) {
    return (
      <Link to={to} className={cn(classes, 'rounded-lg')} aria-label="ChatSphere home">
        {content}
      </Link>
    );
  }

  return <span className={classes}>{content}</span>;
}
