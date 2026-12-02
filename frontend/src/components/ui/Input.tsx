import { forwardRef, useId } from 'react';
import type { InputHTMLAttributes, ReactNode } from 'react';
import { cn } from '@/lib/utils';

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string;
  hint?: string;
  error?: string;
  leftIcon?: ReactNode;
  rightSlot?: ReactNode;
  containerClassName?: string;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  { label, hint, error, leftIcon, rightSlot, className, containerClassName, id, ...props },
  ref,
) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  const hintId = hint ? `${inputId}-hint` : undefined;
  const errorId = error ? `${inputId}-error` : undefined;

  return (
    <div className={cn('space-y-1.5', containerClassName)}>
      <label htmlFor={inputId} className="block text-[13px] font-medium text-mist-200">
        {label}
      </label>

      <div className="relative">
        {leftIcon ? (
          <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-mist-500">
            {leftIcon}
          </span>
        ) : null}

        <input
          ref={ref}
          id={inputId}
          aria-invalid={error ? true : undefined}
          aria-describedby={cn(hintId, errorId) || undefined}
          className={cn(
            'h-11 w-full rounded-xl border bg-ink-850/80 px-3.5 text-sm text-mist-100 shadow-inner shadow-black/10',
            'placeholder:text-mist-500 transition-colors',
            'focus:border-brand-400/60 focus:bg-ink-850 focus:outline-none focus:ring-4 focus:ring-brand-500/10',
            leftIcon ? 'pl-10' : '',
            rightSlot ? 'pr-11' : '',
            error
              ? 'border-danger-400/60 focus:border-danger-400/70 focus:ring-danger-400/10'
              : 'border-white/10 hover:border-white/20',
            className,
          )}
          {...props}
        />

        {rightSlot ? <span className="absolute inset-y-0 right-1.5 flex items-center">{rightSlot}</span> : null}
      </div>

      {error ? (
        <p id={errorId} className="text-xs font-medium text-danger-400" role="alert">
          {error}
        </p>
      ) : hint ? (
        <p id={hintId} className="text-xs text-mist-500">
          {hint}
        </p>
      ) : null}
    </div>
  );
});
