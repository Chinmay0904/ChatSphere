import { useNavigate } from 'react-router-dom';
import { Bell, LogOut, MessageSquare, Settings, Users } from 'lucide-react';
import { NavLink, Link } from 'react-router-dom';
import { LogoMark } from '@/components/ui/Logo';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { useToast } from '@/components/ui/toastStore';
import { useHealth } from '@/lib/api/health';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import { useUiStore } from '@/stores/useUiStore';
import { Moon, Sun } from 'lucide-react';

const navItems = [
  { to: '/app', label: 'Chats', icon: MessageSquare, end: true },
  { to: '/app/settings', label: 'Settings', icon: Settings, end: false },
] as const;

export function AppSidebar({ className }: { className?: string }) {
  const navigate = useNavigate();
  const { toast } = useToast();
  const health = useHealth();
  const user = useAuthStore((state) => state.user);
  const logout = useAuthStore((state) => state.logout);

  const apiState = health.isPending ? 'checking' : health.data?.status === 'UP' ? 'online' : 'offline';
  const apiLabel =
    apiState === 'checking'
      ? 'Checking API…'
      : apiState === 'online'
        ? 'API connected'
        : 'API offline — start the backend to connect';

  async function handleLogout() {
    await logout();
    navigate('/login', { replace: true });
  }

  return (
    <aside
      className={cn(
        'flex w-[76px] shrink-0 flex-col items-center border-r border-white/[0.06] bg-ink-900 py-4',
        className,
      )}
      aria-label="Application"
    >
      <Link
        to="/"
        className="rounded-xl transition-opacity hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
        aria-label="ChatSphere home"
      >
        <LogoMark size={34} />
      </Link>

      <nav className="mt-7 flex w-full flex-col items-center gap-1.5" aria-label="Main">
        {navItems.map(({ to, label, icon: Icon, end }) => (
          <NavLink
            key={to}
            to={to}
            end={end}
            aria-label={label}
            title={label}
            className={({ isActive }) =>
              cn(
                'group relative flex h-11 w-11 items-center justify-center rounded-xl transition-colors',
                'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80',
                isActive
                  ? 'bg-brand-500/15 text-brand-300'
                  : 'text-mist-500 hover:bg-white/[0.05] hover:text-mist-200',
              )
            }
          >
            {({ isActive }) => (
              <>
                <Icon className="h-[19px] w-[19px]" strokeWidth={1.9} aria-hidden="true" />
                {isActive ? (
                  <span
                    className="absolute -left-[13px] h-5 w-[3px] rounded-r-full bg-brand-400"
                    aria-hidden="true"
                  />
                ) : null}
              </>
            )}
          </NavLink>
        ))}

        <span className="my-1 h-px w-7 bg-white/[0.07]" aria-hidden="true" />

        <button
          type="button"
          onClick={() =>
            toast({
              title: 'Start a direct chat',
              description: 'Use the compose button in Messages to search for a registered user.',
              tone: 'info',
            })
          }
          className="flex h-11 w-11 items-center justify-center rounded-xl text-mist-500 transition-colors hover:bg-white/[0.05] hover:text-mist-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
          aria-label="Contacts"
          title="Contacts"
        >
          <Users className="h-[19px] w-[19px]" strokeWidth={1.9} aria-hidden="true" />
        </button>

        <button
          type="button"
          onClick={() =>
            toast({
              title: 'Notifications arrive in Phase 4',
              description: 'In-app notifications are driven by Kafka events after commit.',
              tone: 'info',
            })
          }
          className="flex h-11 w-11 items-center justify-center rounded-xl text-mist-500 transition-colors hover:bg-white/[0.05] hover:text-mist-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
          aria-label="Notifications"
          title="Notifications (Phase 4)"
        >
          <Bell className="h-[19px] w-[19px]" strokeWidth={1.9} aria-hidden="true" />
        </button>
      </nav>

      <div className="mt-auto flex flex-col items-center gap-3">
        <button
          type="button"
          className="group flex h-8 w-8 items-center justify-center rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
          title={apiLabel}
          aria-label={apiLabel}
        >
          <span
            className={cn(
              'h-2 w-2 rounded-full transition-colors',
              apiState === 'online' && 'bg-online-400 shadow-[0_0_10px_rgba(70,221,159,0.7)]',
              apiState === 'offline' && 'bg-warning-400',
              apiState === 'checking' && 'animate-pulse-soft bg-mist-500',
            )}
            aria-hidden="true"
          />
        </button>

        <button
          type="button"
          onClick={() => useUiStore.getState().toggleTheme()}
          className="flex h-9 w-9 items-center justify-center rounded-lg text-mist-500 transition-colors hover:bg-white/[0.05] hover:text-mist-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
          aria-label="Toggle theme"
          title="Toggle theme"
        >
          {useUiStore.getState().theme === 'dark' ? (
            <Sun className="h-[17px] w-[17px]" strokeWidth={1.9} aria-hidden="true" />
          ) : (
            <Moon className="h-[17px] w-[17px]" strokeWidth={1.9} aria-hidden="true" />
          )}
        </button>

        <button
          type="button"
          onClick={handleLogout}
          className="flex h-9 w-9 items-center justify-center rounded-lg text-mist-500 transition-colors hover:bg-white/[0.05] hover:text-mist-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80"
          aria-label="Sign out"
          title="Sign out"
        >
          <LogOut className="h-[17px] w-[17px]" strokeWidth={1.9} aria-hidden="true" />
        </button>

        <Link
          to="/app/settings"
          className="rounded-full focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-400/80 focus-visible:ring-offset-2 focus-visible:ring-offset-ink-900"
          aria-label={`Open settings for ${user?.displayName ?? 'your profile'}`}
        >
          <ProfileAvatar
            name={user?.displayName ?? 'Your profile'}
            src={user?.avatarUrl}
            presence="online"
            showPresence
            size="sm"
          />
        </Link>
      </div>

      <span className="sr-only" role="status" aria-live="polite">
        {apiLabel}
      </span>
    </aside>
  );
}
