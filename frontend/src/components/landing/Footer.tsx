import { Link } from 'react-router-dom';
import { GitHubIcon } from '@/components/ui/GitHubIcon';
import { Logo } from '@/components/ui/Logo';
import { APP_PHASE_LABEL, GITHUB_REPO_URL } from '@/lib/constants';

const productLinks = [
  { label: 'Features', href: '#features' },
  { label: 'Live demo', to: '/app' },
  { label: 'Create account', to: '/register' },
  { label: 'Sign in', to: '/login' },
];

const stackItems = ['Spring Boot 3.5', 'PostgreSQL 16 + Flyway', 'Redis 7', 'Apache Kafka 3.9', 'React 19 + TypeScript'];

export function Footer() {
  return (
    <footer className="border-t border-white/[0.06] bg-ink-950">
      <div className="mx-auto max-w-7xl px-5 py-14 sm:px-8">
        <div className="grid gap-10 md:grid-cols-[1.4fr_1fr_1fr_1fr]">
          <div>
            <Logo to="/" />
            <p className="mt-4 max-w-xs text-sm leading-relaxed text-mist-500">
              A real-time messaging platform built as a portfolio project — designed, engineered and
              documented in the open.
            </p>
            <div className="mt-5 inline-flex items-center gap-2 rounded-full border border-white/[0.07] bg-white/[0.03] px-3 py-1.5 text-[11px] text-mist-400">
              <span className="h-1.5 w-1.5 rounded-full bg-online-400" aria-hidden="true" />
              {APP_PHASE_LABEL}
            </div>
          </div>

          <nav aria-label="Product">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-mist-300">Product</h2>
            <ul className="mt-4 space-y-2.5">
              {productLinks.map((link) => (
                <li key={link.label}>
                  {link.to ? (
                    <Link
                      to={link.to}
                      className="text-sm text-mist-500 transition-colors hover:text-mist-100"
                    >
                      {link.label}
                    </Link>
                  ) : (
                    <a
                      href={link.href}
                      className="text-sm text-mist-500 transition-colors hover:text-mist-100"
                    >
                      {link.label}
                    </a>
                  )}
                </li>
              ))}
            </ul>
          </nav>

          <div>
            <h2 className="text-xs font-semibold uppercase tracking-wider text-mist-300">
              Engineering
            </h2>
            <ul className="mt-4 space-y-2.5 text-sm text-mist-500">
              {stackItems.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </div>

          <div>
            <h2 className="text-xs font-semibold uppercase tracking-wider text-mist-300">Project</h2>
            <ul className="mt-4 space-y-2.5">
              <li>
                <a
                  href={GITHUB_REPO_URL}
                  target="_blank"
                  rel="noreferrer noopener"
                  className="inline-flex items-center gap-2 text-sm text-mist-500 transition-colors hover:text-mist-100"
                  title="GitHub repository"
                >
                  <GitHubIcon className="h-4 w-4" />
                  GitHub repository
                </a>
              </li>
              <li className="text-sm text-mist-500">Architecture docs</li>
              <li className="text-sm text-mist-500">API contract</li>
              <li className="text-sm text-mist-500">Database schema</li>
            </ul>
          </div>
        </div>

        <div className="mt-12 flex flex-col items-start justify-between gap-3 border-t border-white/[0.06] pt-6 text-xs text-mist-500 sm:flex-row sm:items-center">
          <p>© 2026 ChatSphere. Built as a portfolio project.</p>
          <p>
            Everything from direct threads to groups, receipts and notifications runs against the
            real API. CI verifies both apps on every push.
          </p>
        </div>
      </div>
    </footer>
  );
}
