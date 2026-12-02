import { useEffect } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { Logo } from '@/components/ui/Logo';
import { buttonStyles } from '@/components/ui/buttonStyles';

function ScrollToTop() {
  const { pathname } = useLocation();

  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'auto' });
  }, [pathname]);

  return null;
}

export function RootLayout() {
  return (
    <>
      <ScrollToTop />
      <Outlet />
    </>
  );
}

export function RouteError() {
  return (
    <div className="flex min-h-dvh flex-col items-center justify-center gap-5 bg-ink-950 px-6 text-center">
      <Logo size={36} to="/" />
      <div>
        <h1 className="font-display text-2xl font-semibold text-white">Something went wrong</h1>
        <p className="mt-2 max-w-sm text-sm text-mist-400">
          This route failed to render. Reload the page, or head back to the landing page.
        </p>
      </div>
      <div className="flex gap-2">
        <button type="button" onClick={() => window.location.reload()} className={buttonStyles('primary', 'md')}>
          Reload
        </button>
        <a href="/" className={buttonStyles('secondary', 'md')}>
          Go home
        </a>
      </div>
    </div>
  );
}
