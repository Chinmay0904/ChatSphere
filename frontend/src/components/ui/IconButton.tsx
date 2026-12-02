import type { ButtonHTMLAttributes } from 'react';
import { cn } from '@/lib/utils';

interface IconButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  label: string;
  active?: boolean;
  tone?: 'default' | 'brand' | 'danger';
}

const tones = {
  default: 'text-mist-400 hover:bg-white/[0.07] hover:text-mist-100',
  brand: 'text-brand-300 hover:bg-brand-500/10 hover:text-brand-200',
  danger: 'text-danger-400 hover:bg-danger-400/10 hover:text-danger-400',
};

export function IconButton({
  label,
  active = false,
  tone = 'default',
  className,
  children,
  type = 'button',
  ...props
}: IconButtonProps) {
  return (
    <button
      type={type}
      aria-label={label}
      title={label}
      className={cn(
        'inline-flex h-9 w-9 items-center justify-center rounded-lg transition-colors',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80',
        'disabled:pointer-events-none disabled:opacity-40',
        tones[tone],
        active && 'bg-brand-500/15 text-brand-200',
        className,
      )}
      {...props}
    >
      {children}
    </button>
  );
}
