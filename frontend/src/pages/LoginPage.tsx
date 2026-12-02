import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AlertTriangle, ArrowRight, Eye, EyeOff, Loader2, LockKeyhole, Mail } from 'lucide-react';
import { AuthLayout } from '@/components/auth/AuthLayout';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { loginSchema, type LoginValues } from '@/lib/validation/auth';
import { useAuthStore } from '@/stores/useAuthStore';

const rootMessages: Record<string, string> = {
  INVALID_CREDENTIALS: 'The email/username or password is incorrect.',
  ACCOUNT_SUSPENDED: 'This account is suspended and cannot sign in.',
  SESSION_EXPIRED: 'Your session expired. Sign in again to continue.',
};

export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [showPassword, setShowPassword] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const login = useAuthStore((state) => state.login);
  const status = useAuthStore((state) => state.status);
  const error = useAuthStore((state) => state.error);

  const state = location.state as { from?: string; sessionExpired?: boolean } | null;
  const submitting = status === 'AUTHENTICATING';

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: '', password: '' },
  });

  async function onSubmit(values: LoginValues) {
    setNotice(null);

    const ok = await login({ identifier: values.identifier.trim(), password: values.password });

    if (ok) {
      navigate(state?.from && state.from.startsWith('/app') ? state.from : '/app', {
        replace: true,
      });
      return;
    }

    const failure = useAuthStore.getState();
    const fieldErrors = failure.error?.fieldErrors ?? {};
    let attached = false;

    for (const [field, message] of Object.entries(fieldErrors)) {
      if (field === 'identifier' || field === 'password') {
        setError(field, { type: 'server', message });
        attached = true;
      }
    }

    if (!attached) {
      setError('root', {
        type: 'server',
        message:
          failure.error?.message ??
          rootMessages[failure.status] ??
          'Sign-in failed. Please try again.',
      });
    }
  }

  const bannerMessage = state?.sessionExpired
    ? rootMessages.SESSION_EXPIRED
    : (errors.root?.message ??
      (status === 'INVALID_CREDENTIALS' || status === 'ACCOUNT_SUSPENDED'
        ? (error?.message ?? rootMessages[status])
        : null));

  return (
    <AuthLayout mode="login">
      <div className="animate-fade-up">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-300/90">Welcome back</p>
        <h2 className="mt-2 font-display text-3xl font-semibold tracking-tight text-white">
          Sign in to ChatSphere
        </h2>
        <p className="mt-2 text-sm text-mist-400">
          Use your email address or username. Sessions are held in a secure HttpOnly cookie.
        </p>

        <form className="mt-7 space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
          <Input
            label="Email or username"
            placeholder="maya@example.com"
            autoComplete="username"
            leftIcon={<Mail className="h-4 w-4" aria-hidden="true" />}
            error={errors.identifier?.message}
            disabled={submitting}
            {...register('identifier')}
          />

          <Input
            label="Password"
            type={showPassword ? 'text' : 'password'}
            placeholder="Enter your password"
            autoComplete="current-password"
            leftIcon={<LockKeyhole className="h-4 w-4" aria-hidden="true" />}
            error={errors.password?.message}
            disabled={submitting}
            rightSlot={
              <button
                type="button"
                onClick={() => setShowPassword((value) => !value)}
                className="flex h-8 w-8 items-center justify-center rounded-lg text-mist-500 transition-colors hover:bg-white/5 hover:text-mist-200"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            }
            {...register('password')}
          />

          <div className="flex items-center justify-between gap-3">
            <p className="text-[11px] text-mist-500">Stay signed in while the tab is open.</p>
            <button
              type="button"
              onClick={() => setNotice('Password reset is planned for a later phase.')}
              className="rounded text-xs font-medium text-brand-300 transition-colors hover:text-brand-200"
            >
              Forgot password?
            </button>
          </div>

          {bannerMessage ? (
            <div
              role="alert"
              className={
                status === 'ACCOUNT_SUSPENDED'
                  ? 'flex items-start gap-2.5 rounded-xl border border-danger-400/25 bg-danger-400/10 p-3 text-xs leading-relaxed text-danger-400'
                  : 'flex items-start gap-2.5 rounded-xl border border-danger-400/20 bg-danger-400/[0.07] p-3 text-xs leading-relaxed text-mist-200'
              }
            >
              <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>{bannerMessage}</span>
            </div>
          ) : null}

          {notice ? (
            <p role="status" className="text-xs text-mist-400">
              {notice}
            </p>
          ) : null}

          <Button
            type="submit"
            size="lg"
            className="w-full"
            disabled={submitting}
            rightIcon={
              submitting ? (
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              ) : (
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              )
            }
          >
            {submitting ? 'Signing in…' : 'Sign in'}
          </Button>
        </form>

        <p className="mt-6 text-center text-xs text-mist-500">
          New here?{' '}
          <Link to="/register" className="font-medium text-brand-300 hover:text-brand-200">
            Create an account
          </Link>
        </p>
      </div>
    </AuthLayout>
  );
}
