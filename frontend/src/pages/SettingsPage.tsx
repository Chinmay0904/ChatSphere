import { useEffect, useId, useState } from 'react';
import type { ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  ArrowLeft,
  Bell,
  Check,
  ImagePlus,
  Info,
  Loader2,
  LockKeyhole,
  LogOut,
  Moon,
  Palette,
  ShieldAlert,
  Sun,
  Trash2,
  UserRound,
} from 'lucide-react';
import { AppSidebar } from '@/components/app/AppSidebar';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { useToast } from '@/components/ui/toastStore';
import { cn } from '@/lib/utils';
import { profileSchema, type ProfileValues } from '@/lib/validation/auth';
import { useAuthStore } from '@/stores/useAuthStore';

const sections = [
  { id: 'profile', label: 'Profile', icon: UserRound },
  { id: 'appearance', label: 'Appearance', icon: Palette },
  { id: 'notifications', label: 'Notifications', icon: Bell },
  { id: 'security', label: 'Security', icon: LockKeyhole },
  { id: 'danger', label: 'Danger zone', icon: ShieldAlert },
];

interface SectionCardProps {
  id: string;
  title: string;
  description: string;
  icon: typeof UserRound;
  children: ReactNode;
  danger?: boolean;
}

function SectionCard({ id, title, description, icon: Icon, children, danger }: SectionCardProps) {
  return (
    <section
      id={id}
      aria-labelledby={`${id}-heading`}
      className={cn(
        'scroll-mt-24 overflow-hidden rounded-2xl border bg-ink-900/60',
        danger ? 'border-danger-400/20' : 'border-white/[0.07]',
      )}
    >
      <header className="border-b border-white/[0.06] px-5 py-4">
        <div className="flex items-center gap-2.5">
          <span
            className={cn(
              'flex h-8 w-8 items-center justify-center rounded-lg border',
              danger
                ? 'border-danger-400/20 bg-danger-400/10 text-danger-400'
                : 'border-white/10 bg-white/[0.03] text-brand-300',
            )}
          >
            <Icon className="h-4 w-4" aria-hidden="true" />
          </span>
          <div>
            <h2 id={`${id}-heading`} className="text-sm font-semibold text-white">
              {title}
            </h2>
            <p className="text-[11px] text-mist-500">{description}</p>
          </div>
        </div>
      </header>
      <div className="px-5 py-5">{children}</div>
    </section>
  );
}

function Toggle({
  checked,
  onChange,
  label,
  description,
}: {
  checked: boolean;
  onChange: (value: boolean) => void;
  label: string;
  description: string;
}) {
  const id = useId();

  return (
    <div className="flex items-start justify-between gap-4 py-3">
      <div className="min-w-0">
        <p id={`${id}-label`} className="text-[13px] font-medium text-mist-100">
          {label}
        </p>
        <p id={`${id}-description`} className="mt-0.5 text-[11.5px] leading-relaxed text-mist-500">
          {description}
        </p>
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-labelledby={`${id}-label`}
        aria-describedby={`${id}-description`}
        onClick={() => onChange(!checked)}
        className={cn(
          'relative mt-0.5 h-6 w-11 shrink-0 rounded-full border transition-colors',
          'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80 focus-visible:ring-offset-2 focus-visible:ring-offset-ink-950',
          checked ? 'border-brand-400/40 bg-brand-500' : 'border-white/10 bg-ink-700',
        )}
      >
        <span
          className={cn(
            'absolute left-0 top-0.5 h-[1.125rem] w-[1.125rem] rounded-full bg-white shadow-sm transition-transform',
            checked ? 'translate-x-[1.25rem]' : 'translate-x-0.5',
          )}
          aria-hidden="true"
        />
      </button>
    </div>
  );
}

export function SettingsPage() {
  const navigate = useNavigate();
  const { toast } = useToast();
  const user = useAuthStore((state) => state.user);
  const updateProfile = useAuthStore((state) => state.updateProfile);
  const logout = useAuthStore((state) => state.logout);
  const authError = useAuthStore((state) => state.error);

  const [saved, setSaved] = useState(false);
  const [theme, setTheme] = useState<'midnight' | 'light'>(() => {
    try {
      return localStorage.getItem('chatsphere.theme') === 'light' ? 'light' : 'midnight';
    } catch {
      return 'midnight';
    }
  });

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    try {
      localStorage.setItem('chatsphere.theme', theme);
    } catch {
      // ignore storage failures
    }
  }, [theme]);

  const [notifications, setNotifications] = useState({
    direct: true,
    mentions: true,
    product: false,
  });

  const {
    register,
    handleSubmit,
    reset,
    control,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<ProfileValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      displayName: user?.displayName ?? '',
      username: user?.username ?? '',
      bio: user?.bio ?? '',
      avatarUrl: user?.avatarUrl ?? '',
    },
  });

  useEffect(() => {
    if (!user) return;
    reset({
      displayName: user.displayName,
      username: user.username,
      bio: user.bio ?? '',
      avatarUrl: user.avatarUrl ?? '',
    });
  }, [reset, user]);

  const bio = useWatch({ control, name: 'bio' }) ?? '';
  const avatarUrl = useWatch({ control, name: 'avatarUrl' }) ?? '';

  async function onSubmit(values: ProfileValues) {
    setSaved(false);

    const ok = await updateProfile({
      displayName: values.displayName,
      username: values.username,
      bio: values.bio,
      avatarUrl: values.avatarUrl,
    });

    if (ok) {
      setSaved(true);
      toast({
        title: 'Profile updated',
        description: 'Your changes are stored in PostgreSQL and visible across the app.',
        tone: 'success',
      });
      return;
    }

    const failure = useAuthStore.getState();

    if (failure.status === 'SESSION_EXPIRED') {
      navigate('/login', { replace: true, state: { sessionExpired: true } });
      return;
    }

    let attached = false;
    for (const [field, message] of Object.entries(failure.error?.fieldErrors ?? {})) {
      if (field === 'displayName' || field === 'username' || field === 'bio' || field === 'avatarUrl') {
        setError(field, { type: 'server', message });
        attached = true;
      }
    }

    if (!attached) {
      toast({
        title: 'Could not save profile',
        description: failure.error?.message ?? 'Please try again.',
        tone: 'error',
      });
    }
  }

  async function handleLogout() {
    await logout();
    navigate('/login', { replace: true });
  }

  const preview = (title: string, description: string) => toast({ title, description, tone: 'info' });

  return (
    <div className="flex min-h-dvh bg-ink-950">
      <AppSidebar className="hidden md:flex" />

      <div className="flex min-h-dvh min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-3 border-b border-white/[0.06] bg-ink-950/85 px-4 backdrop-blur sm:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <Link
              to="/app"
              className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-mist-400 transition-colors hover:bg-white/[0.06] hover:text-white"
              aria-label="Back to conversations"
            >
              <ArrowLeft className="h-[18px] w-[18px]" />
            </Link>
            <div className="min-w-0">
              <h1 className="truncate font-display text-lg font-semibold tracking-tight text-white">
                Settings
              </h1>
              <p className="hidden truncate text-[11px] text-mist-500 sm:block">
                Signed in as @{user?.username ?? 'unknown'}
              </p>
            </div>
          </div>
          <Button
            variant="secondary"
            size="sm"
            leftIcon={<LogOut className="h-3.5 w-3.5" />}
            onClick={handleLogout}
          >
            Sign out
          </Button>
        </header>

        <div className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 sm:px-6 lg:grid lg:grid-cols-[190px_minmax(0,1fr)] lg:gap-8 lg:py-8">
          <nav aria-label="Settings sections" className="mb-5 lg:mb-0">
            <ul className="flex gap-1 overflow-x-auto pb-1 lg:sticky lg:top-24 lg:flex-col lg:gap-0.5 lg:overflow-visible lg:pb-0">
              {sections.map(({ id, label, icon: Icon }) => (
                <li key={id} className="shrink-0 lg:shrink">
                  <a
                    href={`#${id}`}
                    className="flex items-center gap-2 rounded-lg px-3 py-2 text-[12.5px] font-medium text-mist-400 transition-colors hover:bg-white/[0.04] hover:text-mist-100"
                  >
                    <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                    {label}
                  </a>
                </li>
              ))}
            </ul>
          </nav>

          <div className="space-y-5">
            {saved ? (
              <div
                role="status"
                className="flex items-start gap-2.5 rounded-xl border border-online-400/20 bg-online-400/[0.07] px-4 py-3 text-xs leading-relaxed text-mist-200"
              >
                <Check className="mt-0.5 h-3.5 w-3.5 shrink-0 text-online-400" aria-hidden="true" />
                <span>Saved. Your profile is now updated everywhere you appear.</span>
              </div>
            ) : null}

            <SectionCard
              id="profile"
              title="Profile"
              description="How you appear across conversations"
              icon={UserRound}
            >
              <div className="flex flex-col gap-5 border-b border-white/[0.06] pb-5 sm:flex-row sm:items-center">
                <ProfileAvatar
                  name={user?.displayName ?? 'Your profile'}
                  src={avatarUrl || user?.avatarUrl}
                  presence="online"
                  showPresence
                  size="2xl"
                />
                <div className="min-w-0 flex-1">
                  <p className="text-[13px] font-medium text-mist-100">
                    {user?.displayName ?? 'Your profile'}
                  </p>
                  <p className="text-[11.5px] text-mist-500">
                    @{user?.username ?? 'unknown'} · {user?.role === 'ADMIN' ? 'Administrator' : 'Member'}
                  </p>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <Button
                      variant="secondary"
                      size="sm"
                      leftIcon={<ImagePlus className="h-3.5 w-3.5" />}
                      onClick={() => {
                        document.getElementById('avatarUrl')?.focus();
                        preview(
                          'Paste an image URL',
                          'File uploads are not implemented yet, so profiles reference an existing image.',
                        );
                      }}
                    >
                      Change photo
                    </Button>
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        preview(
                          'Clear the URL field',
                          'Delete the profile picture URL and save to fall back to generated initials.',
                        )
                      }
                    >
                      Guidance
                    </Button>
                  </div>
                </div>
              </div>

              <form className="mt-5 space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="space-y-1.5">
                    <label htmlFor="displayName" className="block text-[13px] font-medium text-mist-200">
                      Display name
                    </label>
                    <input
                      id="displayName"
                      className="h-11 w-full rounded-xl border border-white/10 bg-ink-850/80 px-3.5 text-sm text-mist-100 transition-colors hover:border-white/20 focus:border-brand-400/60 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                      aria-invalid={errors.displayName ? true : undefined}
                      disabled={isSubmitting}
                      {...register('displayName')}
                    />
                    {errors.displayName ? (
                      <p className="text-xs text-danger-400" role="alert">
                        {errors.displayName.message}
                      </p>
                    ) : null}
                  </div>

                  <div className="space-y-1.5">
                    <label htmlFor="username" className="block text-[13px] font-medium text-mist-200">
                      Username
                    </label>
                    <div className="relative">
                      <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-sm text-mist-500">
                        @
                      </span>
                      <input
                        id="username"
                        className="h-11 w-full rounded-xl border border-white/10 bg-ink-850/80 pl-8 pr-3.5 text-sm text-mist-100 transition-colors hover:border-white/20 focus:border-brand-400/60 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                        aria-invalid={errors.username ? true : undefined}
                        disabled={isSubmitting}
                        {...register('username')}
                      />
                    </div>
                    {errors.username ? (
                      <p className="text-xs text-danger-400" role="alert">
                        {errors.username.message}
                      </p>
                    ) : null}
                  </div>

                  <div className="space-y-1.5">
                    <label htmlFor="email" className="block text-[13px] font-medium text-mist-200">
                      Email
                    </label>
                    <input
                      id="email"
                      type="email"
                      value={user?.email ?? ''}
                      readOnly
                      className="h-11 w-full cursor-not-allowed rounded-xl border border-white/10 bg-ink-900/60 px-3.5 text-sm text-mist-400"
                      aria-describedby="email-hint"
                    />
                    <p id="email-hint" className="text-[10.5px] text-mist-600">
                      Changing email requires verification — planned for a later phase.
                    </p>
                  </div>

                  <div className="space-y-1.5">
                    <label htmlFor="avatarUrl" className="block text-[13px] font-medium text-mist-200">
                      Profile picture URL
                    </label>
                    <input
                      id="avatarUrl"
                      type="url"
                      placeholder="https://example.com/avatar.png"
                      className="h-11 w-full rounded-xl border border-white/10 bg-ink-850/80 px-3.5 text-sm text-mist-100 transition-colors hover:border-white/20 focus:border-brand-400/60 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                      aria-invalid={errors.avatarUrl ? true : undefined}
                      disabled={isSubmitting}
                      {...register('avatarUrl')}
                    />
                    {errors.avatarUrl ? (
                      <p className="text-xs text-danger-400" role="alert">
                        {errors.avatarUrl.message}
                      </p>
                    ) : null}
                  </div>
                </div>

                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <label htmlFor="bio" className="block text-[13px] font-medium text-mist-200">
                      About
                    </label>
                    <span className="text-[10.5px] text-mist-600">{bio.length}/280</span>
                  </div>
                  <textarea
                    id="bio"
                    rows={3}
                    maxLength={280}
                    className="w-full resize-none rounded-xl border border-white/10 bg-ink-850/80 px-3.5 py-2.5 text-sm leading-relaxed text-mist-100 transition-colors hover:border-white/20 focus:border-brand-400/60 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                    aria-invalid={errors.bio ? true : undefined}
                    disabled={isSubmitting}
                    {...register('bio')}
                  />
                  {errors.bio ? (
                    <p className="text-xs text-danger-400" role="alert">
                      {errors.bio.message}
                    </p>
                  ) : null}
                </div>

                {authError && !saved && !isDirty ? (
                  <p className="flex items-center gap-1.5 text-[11px] text-mist-500">
                    <Info className="h-3 w-3" aria-hidden="true" />
                    {authError.message}
                  </p>
                ) : null}

                <div className="flex items-center justify-between gap-3 border-t border-white/[0.06] pt-4">
                  <p className="text-[10.5px] text-mist-600">
                    Updates are written to PostgreSQL and scoped to your account.
                  </p>
                  <Button
                    type="submit"
                    size="sm"
                    disabled={isSubmitting}
                    leftIcon={
                      isSubmitting ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                      ) : undefined
                    }
                  >
                    {isSubmitting ? 'Saving…' : 'Save changes'}
                  </Button>
                </div>
              </form>
            </SectionCard>

            <SectionCard
              id="appearance"
              title="Appearance"
              description="Choose between Midnight and Light themes"
              icon={Palette}
            >
              <div className="flex flex-wrap gap-2">
                {[
                  { id: 'midnight' as const, label: 'Midnight', icon: Moon },
                  { id: 'light' as const, label: 'Light', icon: Sun },
                ].map(({ id, label, icon: Icon }) => {
                  const active = theme === id;
                  return (
                    <button
                      key={id}
                      type="button"
                      aria-pressed={active}
                      onClick={() => setTheme(id)}
                      className={cn(
                        'flex items-center gap-2 rounded-xl border px-3 py-2 text-xs font-medium transition-colors',
                        active
                          ? 'border-brand-400/40 bg-brand-500/10 text-brand-200'
                          : 'border-white/10 bg-white/[0.02] text-mist-400 hover:border-white/20 hover:text-mist-200',
                      )}
                    >
                      <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                      {label}
                    </button>
                  );
                })}
              </div>
            </SectionCard>

            <SectionCard
              id="notifications"
              title="Notifications"
              description="In-app preferences (stored locally for now)"
              icon={Bell}
            >
              <div className="divide-y divide-white/[0.06]">
                <Toggle
                  label="Direct messages"
                  description="Notify when someone sends you a direct message."
                  checked={notifications.direct}
                  onChange={(value) => setNotifications((state) => ({ ...state, direct: value }))}
                />
                <Toggle
                  label="Mentions"
                  description="Notify when your name is mentioned in a group."
                  checked={notifications.mentions}
                  onChange={(value) => setNotifications((state) => ({ ...state, mentions: value }))}
                />
                <Toggle
                  label="Product updates"
                  description="Occasional notes about new ChatSphere features."
                  checked={notifications.product}
                  onChange={(value) => setNotifications((state) => ({ ...state, product: value }))}
                />
              </div>
            </SectionCard>

            <SectionCard
              id="security"
              title="Security"
              description="Session and account protections"
              icon={LockKeyhole}
            >
              <dl className="space-y-3 text-[12px]">
                <div className="flex items-center justify-between gap-3">
                  <dt className="text-mist-500">Session storage</dt>
                  <dd className="text-mist-200">HttpOnly cookie · SameSite=Lax</dd>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <dt className="text-mist-500">Idle timeout</dt>
                  <dd className="text-mist-200">30 minutes</dd>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <dt className="text-mist-500">Password hashing</dt>
                  <dd className="text-mist-200">BCrypt · cost 12</dd>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <dt className="text-mist-500">CSRF</dt>
                  <dd className="text-mist-200">Double-submit token</dd>
                </div>
              </dl>
              <div className="mt-4 flex flex-wrap gap-2 border-t border-white/[0.06] pt-4">
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() =>
                    preview(
                      'Sign out of all devices',
                      'Session enumeration and remote revocation ship in a later phase; this signs out the current browser.',
                    )
                  }
                >
                  Sign out of all devices
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => preview('Password change', 'A dedicated endpoint arrives in a later phase.')}
                >
                  Change password
                </Button>
              </div>
            </SectionCard>

            <SectionCard
              id="danger"
              title="Danger zone"
              description="Irreversible account actions"
              icon={ShieldAlert}
              danger
            >
              <p className="text-[12px] leading-relaxed text-mist-400">
                Deleting an account soft-deletes the profile and disables sign-in. This action is
                not exposed in Phase 2.
              </p>
              <Button
                variant="danger"
                size="sm"
                className="mt-3"
                leftIcon={<Trash2 className="h-3.5 w-3.5" />}
                onClick={() =>
                  preview(
                    'Account deletion is disabled',
                    'Account lifecycle endpoints are scheduled for a later phase.',
                  )
                }
              >
                Delete account
              </Button>
            </SectionCard>

            <Badge tone="muted">Profile data is live · other settings are previews</Badge>
          </div>
        </div>
      </div>
    </div>
  );
}
