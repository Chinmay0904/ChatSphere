import { Link } from 'react-router-dom';
import type { ReactNode } from 'react';
import { Database, ShieldCheck, Sparkles, Zap } from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { Badge } from '@/components/ui/Badge';
import { APP_PHASE_LABEL } from '@/lib/constants';

const highlights = [
  { icon: Zap, text: 'Retry-safe sends keyed by a client-generated id' },
  { icon: Database, text: 'Durable history in PostgreSQL with sequence cursors' },
  { icon: ShieldCheck, text: 'HttpOnly sessions, CSRF and participant checks' },
];

interface AuthLayoutProps {
  children: ReactNode;
  mode: 'login' | 'register';
}

export function AuthLayout({ children, mode }: AuthLayoutProps) {
  return (
    <div className="grid min-h-dvh bg-ink-950 lg:grid-cols-[1.05fr_1fr]">
      <aside className="relative hidden flex-col justify-between overflow-hidden border-r border-white/[0.06] bg-ink-900 p-10 lg:flex xl:p-14">
        <div className="pointer-events-none absolute inset-0 bg-grid opacity-40" aria-hidden="true" />
        <div
          className="pointer-events-none absolute -left-20 top-1/3 h-96 w-96 rounded-full bg-brand-500/10 blur-3xl"
          aria-hidden="true"
        />
        <div
          className="pointer-events-none absolute -bottom-24 right-0 h-80 w-80 rounded-full bg-accent-500/10 blur-3xl"
          aria-hidden="true"
        />

        <div className="relative">
          <Logo to="/" />
        </div>

        <div className="relative max-w-md">
          <Badge tone="brand" dot>
            {APP_PHASE_LABEL}
          </Badge>
          <h1 className="mt-5 text-balance font-display text-4xl font-semibold leading-[1.1] tracking-tight text-white xl:text-[2.75rem]">
            Messaging, <span className="text-gradient">engineered end to end.</span>
          </h1>
          <p className="mt-4 text-sm leading-relaxed text-mist-400">
            The interface you are looking at is backed by a real Spring Boot service, a versioned
            PostgreSQL schema and contracts that were frozen before the first component was written.
          </p>

          <ul className="mt-8 space-y-3">
            {highlights.map(({ icon: Icon, text }) => (
              <li key={text} className="flex items-start gap-3 text-[13px] leading-relaxed text-mist-300">
                <span className="mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-lg border border-white/10 bg-white/[0.04] text-brand-300">
                  <Icon className="h-3.5 w-3.5" strokeWidth={1.9} aria-hidden="true" />
                </span>
                {text}
              </li>
            ))}
          </ul>
        </div>

        <div className="relative rounded-2xl border border-white/[0.07] bg-ink-850/70 p-4 backdrop-blur">
          <p className="text-[11px] font-medium text-mist-300">Working today</p>
          <ul className="mt-2 space-y-1.5 text-[11px] leading-relaxed text-mist-400">
            <li>Session auth, profiles and registered-user search</li>
            <li>Direct and group threads with attachments, reactions and replies</li>
            <li>Realtime delivery, receipts, typing, presence and notifications</li>
          </ul>
          <p className="mt-2.5 flex items-center gap-1 text-[10px] text-mist-600">
            <Sparkles className="h-3 w-3" aria-hidden="true" />
            CI runs lint, tests and builds on every push
          </p>
        </div>
      </aside>

      <main className="relative flex min-h-dvh min-w-0 flex-col px-5 py-6 sm:px-8">
        <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(30rem_20rem_at_80%_0%,rgba(124,108,247,0.08),transparent_70%)] lg:hidden" aria-hidden="true" />

        <div className="relative flex items-center justify-between">
          <Logo to="/" className="lg:invisible" />
          <div className="flex items-center gap-1.5 text-xs text-mist-500">
            <span className="hidden sm:inline">
              {mode === 'login' ? 'New to ChatSphere?' : 'Already have an account?'}
            </span>
            <Link
              to={mode === 'login' ? '/register' : '/login'}
              className="rounded-md px-2 py-1 font-medium text-brand-300 transition-colors hover:bg-brand-500/10 hover:text-brand-200"
            >
              {mode === 'login' ? 'Create account' : 'Sign in'}
            </Link>
          </div>
        </div>

        <div className="relative flex flex-1 items-center justify-center py-10">
          <div className="w-full max-w-[420px]">{children}</div>
        </div>

        <p className="relative text-center text-[10.5px] text-mist-600">
          © 2026 ChatSphere · Spring Boot · PostgreSQL · React
        </p>
      </main>
    </div>
  );
}
