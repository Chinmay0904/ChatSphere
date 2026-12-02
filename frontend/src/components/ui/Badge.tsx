import type { ReactNode } from 'react';
import { cn } from '@/lib/utils';

type Tone = 'neutral' | 'brand' | 'success' | 'warning' | 'danger' | 'muted';

const tones: Record<Tone, string> = {
  neutral: 'border-white/10 bg-white/[0.06] text-mist-200',
  brand: 'border-brand-400/25 bg-brand-500/10 text-brand-300',
  success: 'border-online-400/25 bg-online-400/10 text-online-400',
  warning: 'border-warning-400/25 bg-warning-400/10 text-warning-400',
  danger: 'border-danger-400/25 bg-danger-400/10 text-danger-400',
  muted: 'border-white/5 bg-white/[0.03] text-mist-500',
};

interface BadgeProps {
  children: ReactNode;
  tone?: Tone;
  className?: string;
  dot?: boolean;
}

export function Badge({ children, tone = 'neutral', className, dot = false }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-medium leading-5',
        tones[tone],
        className,
      )}
    >
      {dot ? <span className="h-1.5 w-1.5 rounded-full bg-current" aria-hidden="true" /> : null}
      {children}
    </span>
  );
}
