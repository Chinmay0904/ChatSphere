import { useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  AtSign,
  Eye,
  EyeOff,
  Loader2,
  LockKeyhole,
  Mail,
  UserRound,
} from 'lucide-react';
import { AuthLayout } from '@/components/auth/AuthLayout';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { registerSchema, type RegisterValues } from '@/lib/validation/auth';
import { cn, passwordStrength } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';

const strengthColors = [
  'bg-danger-400',
  'bg-danger-400',
  'bg-warning-400',
  'bg-brand-400',
  'bg-online-400',
];

const serverFields = ['displayName', 'username', 'email', 'password'] as const;

export function RegisterPage() {
  const navigate = useNavigate();
  const [showPassword, setShowPassword] = useState(false);

  const registerAccount = useAuthStore((state) => state.register);
  const status = useAuthStore((state) => state.status);
  const error = useAuthStore((state) => state.error);
  const submitting = status === 'REGISTRATION_PENDING';

  const {
    register,
    handleSubmit,
    control,
    setError,
    formState: { errors },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      displayName: '',
      username: '',
      email: '',
      password: '',
      confirmPassword: '',
      acceptTerms: false,
    },
  });

  const password = useWatch({ control, name: 'password' }) ?? '';
  const strength = passwordStrength(password);

  async function onSubmit(values: RegisterValues) {
    const ok = await registerAccount({
      displayName: values.displayName.trim(),
      username: values.username.trim(),
      email: values.email.trim(),
      password: values.password,
    });

    if (ok) {
      navigate('/app', { replace: true });
      return;
    }

    const fieldErrors = useAuthStore.getState().error?.fieldErrors ?? {};
    let attached = false;

    for (const field of serverFields) {
      const message = fieldErrors[field];
      if (message) {
        setError(field, { type: 'server', message });
        attached = true;
      }
    }

    if (!attached) {
      setError('root', {
        type: 'server',
        message:
          useAuthStore.getState().error?.message ??
          'We could not create your account. Please try again.',
      });
    }
  }

  const bannerMessage = errors.root?.message ?? (status === 'REGISTRATION_FAILED' ? error?.message : null);

  return (
    <AuthLayout mode="register">
      <div className="animate-fade-up">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-300/90">Get started</p>
        <h2 className="mt-2 font-display text-3xl font-semibold tracking-tight text-white">
          Create your account
        </h2>
        <p className="mt-2 text-sm text-mist-400">
          One identity for direct messages, groups and presence. No email verification is required
          in this build.
        </p>

        <form className="mt-7 space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Full name"
              placeholder="Maya Chen"
              autoComplete="name"
              leftIcon={<UserRound className="h-4 w-4" aria-hidden="true" />}
              error={errors.displayName?.message}
              disabled={submitting}
              {...register('displayName')}
            />
            <Input
              label="Username"
              placeholder="maya"
              autoComplete="username"
              leftIcon={<AtSign className="h-4 w-4" aria-hidden="true" />}
              error={errors.username?.message}
              hint="Letters, numbers, underscores"
              disabled={submitting}
              {...register('username')}
            />
          </div>

          <Input
            label="Email"
            type="email"
            placeholder="maya@example.com"
            autoComplete="email"
            leftIcon={<Mail className="h-4 w-4" aria-hidden="true" />}
            error={errors.email?.message}
            disabled={submitting}
            {...register('email')}
          />

          <div>
            <Input
              label="Password"
              type={showPassword ? 'text' : 'password'}
              placeholder="At least 8 characters"
              autoComplete="new-password"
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

            {password ? (
              <div className="mt-2 flex items-center gap-2" aria-live="polite">
                <div className="flex flex-1 gap-1" aria-hidden="true">
                  {[0, 1, 2, 3].map((index) => (
                    <span
                      key={index}
                      className={cn(
                        'h-1 flex-1 rounded-full transition-colors',
                        index < strength.score ? strengthColors[strength.score] : 'bg-white/10',
                      )}
                    />
                  ))}
                </div>
                <span className="w-16 text-right text-[10px] text-mist-500">{strength.label}</span>
              </div>
            ) : null}
          </div>

          <Input
            label="Confirm password"
            type={showPassword ? 'text' : 'password'}
            placeholder="Repeat your password"
            autoComplete="new-password"
            leftIcon={<LockKeyhole className="h-4 w-4" aria-hidden="true" />}
            error={errors.confirmPassword?.message}
            disabled={submitting}
            {...register('confirmPassword')}
          />

          <div>
            <label className="flex cursor-pointer items-start gap-2.5 text-xs leading-relaxed text-mist-400">
              <input
                type="checkbox"
                className="mt-0.5 h-3.5 w-3.5 rounded border-white/20 bg-ink-850 accent-brand-500"
                aria-invalid={errors.acceptTerms ? true : undefined}
                {...register('acceptTerms')}
              />
              <span>
                I agree to the{' '}
                <button
                  type="button"
                  onClick={() =>
                    setError('root', { type: 'manual', message: 'Terms are added before launch in Phase 6.' })
                  }
                  className="font-medium text-brand-300 hover:text-brand-200"
                >
                  terms of service
                </button>{' '}
                and understand this is a portfolio preview.
              </span>
            </label>
            {errors.acceptTerms?.message ? (
              <p className="mt-1 text-xs font-medium text-danger-400" role="alert">
                {errors.acceptTerms.message}
              </p>
            ) : null}
          </div>

          {bannerMessage ? (
            <div
              role="alert"
              className="flex items-start gap-2.5 rounded-xl border border-danger-400/20 bg-danger-400/[0.07] p-3 text-xs leading-relaxed text-mist-200"
            >
              <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0 text-danger-400" aria-hidden="true" />
              <span>{bannerMessage}</span>
            </div>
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
            {submitting ? 'Creating account…' : 'Create account'}
          </Button>
        </form>

        <p className="mt-6 text-center text-xs text-mist-500">
          Already have an account?{' '}
          <Link to="/login" className="font-medium text-brand-300 hover:text-brand-200">
            Sign in
          </Link>
        </p>
      </div>
    </AuthLayout>
  );
}
