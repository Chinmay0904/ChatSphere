import { cn } from '@/lib/utils';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'outline' | 'danger';
export type ButtonSize = 'sm' | 'md' | 'lg' | 'icon';

const variants: Record<ButtonVariant, string> = {
  primary:
    'bg-gradient-to-r from-brand-500 to-brand-600 text-white shadow-[0_12px_30px_-14px_rgba(124,108,247,0.9)] hover:from-brand-400 hover:to-brand-500 active:from-brand-600 active:to-brand-600',
  secondary:
    'border border-white/10 bg-white/[0.045] text-mist-100 hover:border-white/20 hover:bg-white/[0.08]',
  ghost: 'text-mist-300 hover:bg-white/[0.06] hover:text-white',
  outline:
    'border border-brand-400/40 bg-brand-500/[0.06] text-brand-200 hover:border-brand-400/70 hover:bg-brand-500/[0.12]',
  danger:
    'border border-danger-400/30 bg-danger-400/10 text-danger-400 hover:border-danger-400/50 hover:bg-danger-400/[0.16]',
};

const sizes: Record<ButtonSize, string> = {
  sm: 'h-9 gap-1.5 rounded-lg px-3.5 text-[13px]',
  md: 'h-11 gap-2 rounded-xl px-5 text-sm',
  lg: 'h-12 gap-2 rounded-xl px-6 text-[15px]',
  icon: 'h-10 w-10 rounded-xl',
};

/** Shared class recipe for both <Button> and link-based calls-to-action. */
export function buttonStyles(variant: ButtonVariant = 'primary', size: ButtonSize = 'md', className?: string) {
  return cn(
    'inline-flex select-none items-center justify-center whitespace-nowrap font-medium transition-all duration-200',
    'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80 focus-visible:ring-offset-2 focus-visible:ring-offset-ink-950',
    'disabled:pointer-events-none disabled:opacity-45',
    variants[variant],
    sizes[size],
    className,
  );
}
