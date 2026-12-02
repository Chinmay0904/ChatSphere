import {
  Bell,
  CheckCheck,
  Image as ImageIcon,
  Lock,
  MessageSquare,
  MoreVertical,
  Paperclip,
  Phone,
  Search,
  Send,
  Settings,
  Smile,
  Users,
  Video,
} from 'lucide-react';
import { LogoMark } from '@/components/ui/Logo';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';

const railItems = [
  { icon: MessageSquare, active: true, label: 'Chats' },
  { icon: Users, active: false, label: 'Contacts' },
  { icon: Bell, active: false, label: 'Notifications' },
  { icon: Settings, active: false, label: 'Settings' },
];

const previewChats = [
  {
    name: 'Design Guild',
    preview: 'Priya: Perfect. See you all at 15:00.',
    time: '12:04',
    gradient: 'from-brand-500 via-violet-500 to-accent-500',
    active: true,
    unread: 3,
  },
  {
    name: 'Maya Chen',
    preview: 'Perfect. Shipping the spec…',
    time: '11:58',
    gradient: 'from-fuchsia-400 to-brand-500',
    active: false,
    unread: 2,
  },
  {
    name: 'Launch Room',
    preview: 'Lena: I’ll verify reconnect…',
    time: '09:31',
    gradient: 'from-accent-500 via-sky-500 to-brand-500',
    active: false,
    unread: 0,
  },
];

export function ProductPreview() {
  return (
    <div className="relative mx-auto mt-14 max-w-5xl animate-fade-up [animation-delay:140ms] sm:mt-20">
      <div
        className="absolute -inset-x-8 -top-8 bottom-0 -z-10 rounded-[2rem] bg-gradient-to-r from-brand-500/20 via-transparent to-accent-500/15 blur-2xl"
        aria-hidden="true"
      />

      <div className="relative rounded-2xl border border-white/10 bg-ink-900/70 p-1.5 shadow-card ring-1 ring-black/40 backdrop-blur sm:p-2">
        <div className="overflow-hidden rounded-[0.85rem] border border-white/[0.07] bg-ink-900">
          {/* Browser chrome */}
          <div className="flex h-9 items-center gap-3 border-b border-white/[0.06] bg-ink-850 px-3">
            <div className="flex gap-1.5" aria-hidden="true">
              <span className="h-2 w-2 rounded-full bg-[#FF6B6B]/70" />
              <span className="h-2 w-2 rounded-full bg-[#F2B95C]/70" />
              <span className="h-2 w-2 rounded-full bg-[#46DD9F]/70" />
            </div>
            <div className="mx-auto flex items-center gap-1.5 rounded-md bg-ink-900 px-3 py-0.5 text-[10px] text-mist-500">
              <Lock className="h-2.5 w-2.5" aria-hidden="true" />
              chatsphere.app/app
            </div>
            <span className="rounded-full border border-brand-400/25 bg-brand-500/10 px-2 py-0.5 text-[9px] font-medium text-brand-300">
              Preview
            </span>
          </div>

          <div
            className="grid h-[360px] grid-cols-1 sm:h-[420px] md:grid-cols-[56px_212px_1fr]"
            aria-hidden="true"
          >
            {/* Icon rail */}
            <div className="hidden flex-col items-center border-r border-white/[0.06] bg-ink-900 py-3 md:flex">
              <LogoMark size={26} />
              <div className="mt-5 flex flex-col items-center gap-1.5">
                {railItems.map(({ icon: Icon, active, label }) => (
                  <div
                    key={label}
                    className={
                      active
                        ? 'relative flex h-9 w-9 items-center justify-center rounded-lg bg-brand-500/15 text-brand-300'
                        : 'flex h-9 w-9 items-center justify-center rounded-lg text-mist-500'
                    }
                  >
                    <Icon className="h-4 w-4" strokeWidth={1.9} />
                    {active ? (
                      <span className="absolute -left-[7px] top-1/2 h-4 w-[2px] -translate-y-1/2 rounded-full bg-brand-400" />
                    ) : null}
                  </div>
                ))}
              </div>
              <div className="mt-auto">
                <ProfileAvatar name="Alex Morgan" size="sm" gradient="from-brand-500 to-accent-500" showPresence presence="online" />
              </div>
            </div>

            {/* Conversation list */}
            <div className="hidden flex-col border-r border-white/[0.06] bg-ink-850/60 md:flex">
              <div className="flex items-center justify-between px-3 pb-2 pt-3">
                <span className="text-[13px] font-semibold text-white">Chats</span>
                <span className="flex h-5 w-5 items-center justify-center rounded-md bg-white/[0.06] text-[13px] leading-none text-mist-300">
                  +
                </span>
              </div>
              <div className="mx-3 mb-2 flex h-7 items-center gap-1.5 rounded-lg border border-white/[0.06] bg-ink-800 px-2 text-[10px] text-mist-500">
                <Search className="h-3 w-3" />
                Search conversations
              </div>
              <div className="space-y-0.5 px-1.5">
                {previewChats.map((chat) => (
                  <div
                    key={chat.name}
                    className={
                      chat.active
                        ? 'flex items-center gap-2 rounded-lg bg-white/[0.07] px-2 py-2 ring-1 ring-white/[0.06]'
                        : 'flex items-center gap-2 rounded-lg px-2 py-2'
                    }
                  >
                    <ProfileAvatar name={chat.name} size="sm" gradient={chat.gradient} showPresence presence={chat.active ? 'online' : 'offline'} />
                    <div className="min-w-0 flex-1">
                      <div className="flex items-baseline justify-between gap-1">
                        <span className="truncate text-[11px] font-medium text-mist-100">{chat.name}</span>
                        <span className="shrink-0 text-[8px] text-mist-500">{chat.time}</span>
                      </div>
                      <div className="mt-0.5 flex items-center justify-between gap-1">
                        <span className="truncate text-[9px] text-mist-500">{chat.preview}</span>
                        {chat.unread > 0 ? (
                          <span className="flex h-3.5 min-w-3.5 items-center justify-center rounded-full bg-brand-500 px-1 text-[8px] font-semibold text-white">
                            {chat.unread}
                          </span>
                        ) : null}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
              <div className="mt-auto border-t border-white/[0.06] px-3 py-2 text-[8px] text-mist-600">
                Demo workspace · sample data
              </div>
            </div>

            {/* Chat pane */}
            <div className="flex min-w-0 flex-col bg-ink-900">
              <div className="flex h-12 items-center gap-2 border-b border-white/[0.06] px-3">
                <ProfileAvatar name="Maya Chen" size="sm" gradient="from-fuchsia-400 to-brand-500" showPresence presence="online" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-[11px] font-semibold text-white">Maya Chen</p>
                  <p className="text-[9px] text-online-400">Online</p>
                </div>
                <Phone className="h-3.5 w-3.5 text-mist-500" />
                <Video className="h-3.5 w-3.5 text-mist-500" />
                <MoreVertical className="h-3.5 w-3.5 text-mist-500" />
              </div>

              <div className="flex-1 space-y-2.5 overflow-hidden bg-dots px-3 py-3">
                <div className="flex justify-center">
                  <span className="rounded-full bg-ink-800/80 px-2 py-0.5 text-[8px] text-mist-500">Today</span>
                </div>

                <div className="max-w-[80%]">
                  <div className="rounded-xl rounded-bl-sm border border-white/[0.06] bg-ink-750 px-2.5 py-1.5 text-[10.5px] leading-relaxed text-mist-200">
                    Morning! I pushed the new empty states to the playground — worth a look when you
                    have five.
                  </div>
                  <p className="mt-0.5 text-[8px] text-mist-600">09:02</p>
                </div>

                <div className="ml-auto max-w-[78%]">
                  <div className="rounded-xl rounded-br-sm bg-gradient-to-br from-brand-600 to-brand-500 px-2.5 py-1.5 text-[10.5px] leading-relaxed text-white">
                    On it. The dashboard one especially?
                  </div>
                  <p className="mt-0.5 flex items-center justify-end gap-1 text-[8px] text-mist-500">
                    09:04 <CheckCheck className="h-2.5 w-2.5 text-accent-400" />
                  </p>
                </div>

                <div className="max-w-[80%]">
                  <div className="overflow-hidden rounded-xl rounded-bl-sm border border-white/[0.06] bg-ink-750">
                    <div className="flex h-16 items-center justify-center bg-gradient-to-br from-brand-500 via-violet-500 to-accent-500">
                      <ImageIcon className="h-5 w-5 text-white/70" />
                    </div>
                    <div className="px-2.5 py-1.5">
                      <p className="text-[10px] text-mist-300">empty-states-v3.png</p>
                      <p className="text-[8px] text-mist-600">1.8 MB · PNG</p>
                    </div>
                  </div>
                  <p className="mt-0.5 text-[8px] text-mist-600">09:05</p>
                </div>

                <div className="ml-auto max-w-[78%]">
                  <div className="rounded-xl rounded-br-sm bg-gradient-to-br from-brand-600 to-brand-500 px-2.5 py-1.5 text-[10.5px] leading-relaxed text-white">
                    That’s a big improvement. The shimmer reads as loading without feeling busy.
                  </div>
                  <p className="mt-0.5 flex items-center justify-end gap-1 text-[8px] text-mist-500">
                    09:11 <CheckCheck className="h-2.5 w-2.5 text-accent-400" />
                  </p>
                </div>

                <div className="flex max-w-[45%] items-center gap-1.5 rounded-full border border-white/[0.07] bg-ink-800 px-2.5 py-1 text-[9px] text-mist-400">
                  <span className="flex gap-0.5">
                    <span className="h-1 w-1 animate-pulse-soft rounded-full bg-mist-400" />
                    <span className="h-1 w-1 animate-pulse-soft rounded-full bg-mist-400 [animation-delay:200ms]" />
                    <span className="h-1 w-1 animate-pulse-soft rounded-full bg-mist-400 [animation-delay:400ms]" />
                  </span>
                  Maya is typing
                </div>
              </div>

              <div className="flex items-center gap-2 border-t border-white/[0.06] px-3 py-2">
                <Paperclip className="h-3.5 w-3.5 text-mist-500" />
                <div className="flex h-8 flex-1 items-center rounded-lg border border-white/[0.06] bg-ink-850 px-2.5 text-[10px] text-mist-600">
                  Message Maya…
                </div>
                <Smile className="h-3.5 w-3.5 text-mist-500" />
                <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-gradient-to-br from-brand-500 to-brand-600">
                  <Send className="h-3 w-3 text-white" />
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Floating status cards (decorative) */}
      <div
        className="absolute -left-4 bottom-14 hidden animate-float items-center gap-2 rounded-xl border border-white/10 bg-ink-800/95 px-3 py-2 shadow-card backdrop-blur lg:flex"
        aria-hidden="true"
      >
        <span className="flex h-6 w-6 items-center justify-center rounded-lg bg-online-400/15 text-online-400">
          <CheckCheck className="h-3.5 w-3.5" />
        </span>
        <div>
          <p className="text-[10px] font-medium text-mist-100">Delivered &amp; read</p>
          <p className="text-[9px] text-mist-500">Receipts across devices</p>
        </div>
      </div>

      <div
        className="absolute -right-5 top-28 hidden animate-float items-center gap-2 rounded-xl border border-white/10 bg-ink-800/95 px-3 py-2 shadow-card backdrop-blur [animation-delay:1.5s] xl:flex"
        aria-hidden="true"
      >
        <div className="flex -space-x-2">
          <ProfileAvatar name="Maya Chen" size="xs" gradient="from-fuchsia-400 to-brand-500" />
          <ProfileAvatar name="Kaito Tanaka" size="xs" gradient="from-sky-400 to-indigo-500" />
          <ProfileAvatar name="Lena Fischer" size="xs" gradient="from-rose-400 to-pink-500" />
        </div>
        <div>
          <p className="text-[10px] font-medium text-mist-100">8 online now</p>
          <p className="text-[9px] text-mist-500">Presence via Redis</p>
        </div>
      </div>
    </div>
  );
}
