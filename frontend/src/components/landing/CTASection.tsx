import { ArrowRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { buttonStyles } from '@/components/ui/buttonStyles';
import { GitHubIcon } from '@/components/ui/GitHubIcon';
import { APP_PHASE_LABEL, GITHUB_REPO_URL } from '@/lib/constants';

export function CTASection() {
  return (
    <section className="relative border-t border-white/[0.06] py-20 sm:py-24">
      <div className="mx-auto max-w-7xl px-5 sm:px-8">
        <div className="relative overflow-hidden rounded-3xl border border-brand-400/20 bg-ink-900 px-6 py-12 text-center sm:px-12 sm:py-16">
          <div
            className="pointer-events-none absolute inset-0 bg-[radial-gradient(40rem_20rem_at_50%_-20%,rgba(124,108,247,0.35),transparent_70%)]"
            aria-hidden="true"
          />
          <div
            className="pointer-events-none absolute inset-0 bg-[radial-gradient(30rem_18rem_at_80%_120%,rgba(28,195,224,0.18),transparent_70%)]"
            aria-hidden="true"
          />
          <div className="pointer-events-none absolute inset-0 bg-grid opacity-40" aria-hidden="true" />

          <div className="relative">
            <p className="text-xs font-semibold uppercase tracking-[0.22em] text-brand-300/90">
              {APP_PHASE_LABEL}
            </p>
            <h2 className="mx-auto mt-4 max-w-2xl text-balance font-display text-3xl font-semibold tracking-tight text-white sm:text-4xl">
              Real accounts. Real conversations. Persisted history.
            </h2>
            <p className="mx-auto mt-4 max-w-xl text-sm leading-relaxed text-mist-400 sm:text-[15px]">
              Create an account, find someone by name or username, and start a direct thread or a
              group. Messages, attachments and receipts arrive in realtime and survive a reload.
            </p>

            <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
              <Link to="/app" className={buttonStyles('primary', 'lg', 'group w-full sm:w-auto')}>
                Open the app
                <ArrowRight className="h-4 w-4 transition-transform group-hover:translate-x-0.5" />
              </Link>
              <a
                href={GITHUB_REPO_URL}
                target="_blank"
                rel="noreferrer noopener"
                className={buttonStyles('secondary', 'lg', 'w-full sm:w-auto')}
                title="GitHub repository (placeholder)"
              >
                <GitHubIcon className="h-4 w-4" />
                View the repository
              </a>
            </div>
            <p className="mt-4 text-xs text-mist-500">
              Sessions, CSRF and participant authorization enforced server-side
            </p>
          </div>
        </div>
      </div>
    </section>
  );
}
