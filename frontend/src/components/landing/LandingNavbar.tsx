import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Menu, X } from 'lucide-react';
import { GitHubIcon } from '@/components/ui/GitHubIcon';
import { Logo } from '@/components/ui/Logo';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { buttonStyles } from '@/components/ui/buttonStyles';
import { GITHUB_REPO_URL } from '@/lib/constants';
import { useAuthStore } from '@/stores/useAuthStore';

const links = [
  { href: '#features', label: 'Features' },
  { href: '#preview', label: 'Product' },
  { href: '#stack', label: 'Stack' },
  { href: '#roadmap', label: 'Roadmap' },
];

export function LandingNavbar() {
  const [open, setOpen] = useState(false);
  const user = useAuthStore((state) => state.user);

  return (
    <header className="sticky top-0 z-50 border-b border-white/[0.06] bg-ink-950/75 backdrop-blur-xl">
      <div className="flex h-16 w-full items-center justify-between gap-6 px-5 sm:px-8">
        <Logo to="/" />

        <nav className="hidden items-center gap-1 md:flex" aria-label="Primary">
          {links.map((link) => (
            <a
              key={link.href}
              href={link.href}
              className="rounded-lg px-3 py-2 text-sm font-medium text-mist-400 transition-colors hover:bg-white/[0.04] hover:text-white"
            >
              {link.label}
            </a>
          ))}
        </nav>

        <div className="hidden items-center gap-2 md:flex">
          <a
            href={GITHUB_REPO_URL}
            target="_blank"
            rel="noreferrer noopener"
            className="mr-1 inline-flex h-9 w-9 items-center justify-center rounded-lg text-mist-400 transition-colors hover:bg-white/[0.06] hover:text-white"
            aria-label="ChatSphere on GitHub"
            title="GitHub repository (placeholder)"
          >
            <GitHubIcon className="h-[18px] w-[18px]" />
          </a>
          {user ? (
            <>
              <Link
                to="/app/settings"
                className="flex items-center gap-2 rounded-lg px-2.5 py-1.5 text-sm font-medium text-mist-200 transition-colors hover:bg-white/[0.06] hover:text-white"
              >
                <ProfileAvatar name={user.displayName || user.username} src={user.avatarUrl} size="xs" />
                <span className="max-w-[140px] truncate">{user.displayName || user.username}</span>
              </Link>
              <Link to="/app" className={buttonStyles('primary', 'sm', 'group')}>
                Open app
                <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
              </Link>
            </>
          ) : (
            <>
              <Link to="/login" className={buttonStyles('ghost', 'sm')}>
                Sign in
              </Link>
              <Link to="/register" className={buttonStyles('primary', 'sm', 'group')}>
                Get started
                <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
              </Link>
            </>
          )}
        </div>

        <button
          type="button"
          onClick={() => setOpen((value) => !value)}
          className="inline-flex h-9 w-9 items-center justify-center rounded-lg text-mist-300 transition-colors hover:bg-white/[0.06] hover:text-white md:hidden"
          aria-label={open ? 'Close navigation' : 'Open navigation'}
          aria-expanded={open}
          aria-controls="mobile-nav"
        >
          {open ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {open ? (
        <div
          id="mobile-nav"
          className="border-t border-white/[0.06] bg-ink-950/95 px-5 pb-5 pt-3 md:hidden"
        >
          <nav className="flex flex-col gap-1" aria-label="Mobile">
            {links.map((link) => (
              <a
                key={link.href}
                href={link.href}
                onClick={() => setOpen(false)}
                className="rounded-lg px-3 py-2.5 text-sm font-medium text-mist-300 transition-colors hover:bg-white/[0.05] hover:text-white"
              >
                {link.label}
              </a>
            ))}
          </nav>
          <div className="mt-4 flex flex-col gap-2 border-t border-white/[0.06] pt-4">
            <Link
              to="/login"
              className={buttonStyles('secondary', 'md')}
              onClick={() => setOpen(false)}
            >
              Sign in
            </Link>
            <Link
              to="/register"
              className={buttonStyles('primary', 'md')}
              onClick={() => setOpen(false)}
            >
              Get started
            </Link>
          </div>
        </div>
      ) : null}
    </header>
  );
}
