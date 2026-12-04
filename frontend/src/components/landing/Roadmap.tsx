import { SectionHeading } from '@/components/landing/SectionHeading';
import { cn } from '@/lib/utils';

const phases = [
  {
    id: '01',
    title: 'Foundation',
    detail: 'Contracts, schema, design system, app shell',
    status: 'complete',
  },
  { id: '02', title: 'Identity', detail: 'Sessions, registration, login, profiles, search', status: 'complete' },
  {
    id: '03',
    title: 'Direct messaging',
    detail: 'Conversations, persisted history, unread counts, attachments, edits, search',
    status: 'complete',
  },
  { id: '04', title: 'Real-time', detail: 'STOMP delivery, presence, typing, reconnects', status: 'complete' },
  {
    id: '05',
    title: 'Scale-out',
    detail: 'Groups, receipts, notifications, blocks, Kafka outbox',
    status: 'complete',
  },
  {
    id: '06',
    title: 'Launch',
    detail: 'CI/CD and docs shipped; public demo and deployment next',
    status: 'current',
  },
] as const;

export function Roadmap() {
  return (
    <section id="roadmap" className="relative border-t border-white/[0.06] py-20 sm:py-24">
      <div className="mx-auto max-w-7xl px-5 sm:px-8">
        <SectionHeading
          eyebrow="Roadmap"
          title="Built in public, one defensible phase at a time."
          description="Each phase ships a working slice, verified end to end before the next one starts. No orphaned screens and no fake endpoints."
        />

        <ol className="mt-12 grid gap-3 sm:grid-cols-2 lg:grid-cols-6">
          {phases.map((phase) => (
            <li key={phase.id}>
              <div
                className={cn(
                  'relative flex h-full flex-col rounded-2xl border p-4',
                  phase.status === 'current'
                    ? 'border-brand-400/30 bg-gradient-to-b from-brand-500/[0.12] to-ink-900/60'
                    : 'border-white/[0.07] bg-ink-900/40',
                )}
              >
                <div className="flex items-center justify-between">
                  <span
                    className={cn(
                      'font-mono text-[11px]',
                      phase.status === 'current' ? 'text-brand-300' : 'text-mist-500',
                    )}
                  >
                    {phase.id}
                  </span>
                  <span
                    className={cn(
                      'h-1.5 w-1.5 rounded-full',
                      phase.status === 'current'
                        ? 'bg-warning-400'
                        : phase.status === 'complete'
                          ? 'bg-online-400'
                          : 'bg-ink-600',
                    )}
                    aria-hidden="true"
                  />
                </div>
                <p className="mt-4 text-sm font-medium text-mist-100">{phase.title}</p>
                <p className="mt-1.5 text-xs leading-relaxed text-mist-500">{phase.detail}</p>
                {phase.status === 'current' ? (
                  <span className="mt-3 inline-flex w-fit rounded-full border border-online-400/25 bg-online-400/10 px-2 py-0.5 text-[10px] font-medium text-online-400">
                    In progress
                  </span>
                ) : phase.status === 'complete' ? (
                  <span className="mt-3 inline-flex w-fit rounded-full border border-white/[0.08] bg-white/[0.04] px-2 py-0.5 text-[10px] font-medium text-mist-300">
                    Complete
                  </span>
                ) : null}
              </div>
            </li>
          ))}
        </ol>
      </div>
    </section>
  );
}
