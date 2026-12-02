import { Link } from 'react-router-dom';
import { ArrowLeft, Compass } from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { buttonStyles } from '@/components/ui/buttonStyles';

export function NotFoundPage() {
  return (
    <div className="relative flex min-h-dvh flex-col items-center justify-center overflow-hidden bg-ink-950 px-6 text-center">
      <div className="pointer-events-none absolute inset-0 bg-grid opacity-40" aria-hidden="true" />
      <div
        className="pointer-events-none absolute left-1/2 top-1/3 h-80 w-80 -translate-x-1/2 rounded-full bg-brand-500/15 blur-3xl"
        aria-hidden="true"
      />

      <div className="relative flex flex-col items-center">
        <Logo size={36} to="/" />
        <span className="mt-10 flex h-14 w-14 items-center justify-center rounded-2xl border border-white/10 bg-white/[0.03] text-brand-300">
          <Compass className="h-6 w-6" aria-hidden="true" />
        </span>
        <p className="mt-5 font-mono text-xs uppercase tracking-[0.25em] text-mist-500">Error 404</p>
        <h1 className="mt-2 font-display text-3xl font-semibold tracking-tight text-white">
          This conversation doesn’t exist
        </h1>
        <p className="mt-3 max-w-sm text-sm leading-relaxed text-mist-400">
          The page you followed may have moved, or the link was never valid. Head back to somewhere
          useful.
        </p>

        <div className="mt-7 flex flex-col gap-2 sm:flex-row">
          <Link to="/" className={buttonStyles('primary', 'md')}>
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to home
          </Link>
          <Link to="/app" className={buttonStyles('secondary', 'md')}>
            Open the app
          </Link>
        </div>
      </div>
    </div>
  );
}
