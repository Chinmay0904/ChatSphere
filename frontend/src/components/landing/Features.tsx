import {
  History,
  Radio,
  ShieldCheck,
  UsersRound,
  Workflow,
  Zap,
} from 'lucide-react';
import { SectionHeading } from '@/components/landing/SectionHeading';

const features = [
  {
    icon: Zap,
    title: 'Real-time by design',
    description:
      'Messages travel over STOMP/WebSocket and are persisted before they are acknowledged. No optimistic lie that disappears on refresh.',
    tag: 'STOMP · transaction-first',
  },
  {
    icon: Radio,
    title: 'Presence that tells the truth',
    description:
      'Heartbeats with short Redis TTLs, so “online” reflects reality instead of a stale database flag from three days ago.',
    tag: 'Redis TTL · 20s heartbeat',
  },
  {
    icon: UsersRound,
    title: 'Groups with actual roles',
    description:
      'Owner, admin and member permissions enforced server-side on every action — not hidden behind a disabled button in the UI.',
    tag: 'OWNER · ADMIN · MEMBER',
  },
  {
    icon: History,
    title: 'History you can scroll',
    description:
      'Server-assigned conversation sequences and keyset pagination keep deep history fast and correctly ordered.',
    tag: 'Sequence cursor',
  },
  {
    icon: ShieldCheck,
    title: 'Security at the boundary',
    description:
      'BCrypt hashing, HttpOnly session cookies, CSRF protection, participant checks and validation on both sides of the wire.',
    tag: 'Sessions · BCrypt · CSRF',
  },
  {
    icon: Workflow,
    title: 'Async where it belongs',
    description:
      'Kafka carries notifications and audit events after commit. The chat path itself never waits on a broker.',
    tag: 'Kafka off the hot path',
  },
];

export function Features() {
  return (
    <section id="features" className="relative border-t border-white/[0.06] py-20 sm:py-28">
      <div className="mx-auto max-w-7xl px-5 sm:px-8">
        <SectionHeading
          eyebrow="What makes it different"
          title={
            <>
              Product polish on the surface.
              <br className="hidden sm:block" /> Engineering discipline underneath.
            </>
          }
          description="Every feature maps to a concrete backend decision you can defend in a design review — not a mockup pretending to be software."
        />

        <div className="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {features.map(({ icon: Icon, title, description, tag }) => (
            <article
              key={title}
              className="group relative flex flex-col rounded-2xl border border-white/[0.07] bg-ink-900/50 p-6 transition-all duration-300 hover:-translate-y-0.5 hover:border-brand-400/25 hover:bg-ink-850/70 hover:shadow-card"
            >
              <span className="flex h-10 w-10 items-center justify-center rounded-xl border border-white/10 bg-gradient-to-br from-brand-500/20 to-accent-500/10 text-brand-300 transition-colors group-hover:text-brand-200">
                <Icon className="h-5 w-5" strokeWidth={1.8} aria-hidden="true" />
              </span>
              <h3 className="mt-5 font-display text-base font-semibold text-white">{title}</h3>
              <p className="mt-2 flex-1 text-sm leading-relaxed text-mist-400">{description}</p>
              <p className="mt-5 border-t border-white/[0.06] pt-3 font-mono text-[10.5px] uppercase tracking-wider text-mist-500">
                {tag}
              </p>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
