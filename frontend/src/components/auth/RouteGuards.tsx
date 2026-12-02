import { Loader2 } from 'lucide-react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { Logo } from '@/components/ui/Logo';
import { useAuthStore } from '@/stores/useAuthStore';

function SessionCheck() {
  return (
    <div className="flex min-h-dvh flex-col items-center justify-center gap-4 bg-ink-950 text-mist-400">
      <Logo size={32} />
      <p className="flex items-center gap-2 text-sm" role="status" aria-live="polite">
        <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
        Checking your session…
      </p>
    </div>
  );
}

/** Blocks protected routes until the server confirms a session. */
export function RequireAuth() {
  const status = useAuthStore((state) => state.status);
  const location = useLocation();

  if (status === 'AUTHENTICATING') {
    return <SessionCheck />;
  }

  if (status !== 'AUTHENTICATED') {
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: location.pathname, sessionExpired: status === 'SESSION_EXPIRED' }}
      />
    );
  }

  return <Outlet />;
}

/** Keeps signed-in users off login/register and sends them back where they were going. */
export function PublicOnly() {
  const status = useAuthStore((state) => state.status);
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;

  if (status === 'AUTHENTICATING') {
    return <SessionCheck />;
  }

  if (status === 'AUTHENTICATED') {
    return <Navigate to={from && from.startsWith('/app') ? from : '/app'} replace />;
  }

  return <Outlet />;
}
