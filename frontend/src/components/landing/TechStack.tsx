import { ArrowRight, Check } from 'lucide-react';
import { SectionHeading } from '@/components/landing/SectionHeading';

const stack = [
  { mark: 'Re', name: 'React 19', role: 'Typed UI + React Router', tone: 'from-cyan-400/20 to-sky-500/10 text-cyan-300' },
  { mark: 'TS', name: 'TypeScript', role: 'Contracts, not guesswork', tone: 'from-blue-400/20 to-indigo-500/10 text-blue-300' },
  { mark: 'SB', name: 'Spring Boot 3.5', role: 'REST, security, STOMP', tone: 'from-emerald-400/20 to-green-500/10 text-emerald-300' },
  { mark: 'PG', name: 'PostgreSQL 16', role: 'Durable history + Flyway', tone: 'from-sky-400/20 to-blue-600/10 text-sky-300' },
  { mark: 'Rd', name: 'Redis 7', role: 'Presence, typing, fan-out', tone: 'from-rose-400/20 to-red-500/10 text-rose-300' },
  { mark: 'Kf', name: 'Kafka 3.9', role: 'Post-commit event stream', tone: 'from-amber-400/20 to-orange-500/10 text-amber-300' },
];

const guarantees = [
  'Migrations own the schema — Hibernate validate catches drift at boot.',
  'One command brings up Postgres, Redis and Kafka for local development.',
  'Builds and tests run in CI exactly the way they run on your machine.',
];

export function TechStack() {
  return (
    <section id="stack" className="relative border-t border-white/[0.06] py-20 sm:py-28">
      <div className="pointer-events-none absolute inset-x-0 top-0 h-80 glow-violet opacity-60" aria-hidden="true" />
      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="grid items-start gap-12 lg:grid-cols-[0.9fr_1.1fr] lg:gap-16">
          <div>
            <SectionHeading
              align="left"
              eyebrow="The stack"
              title="Boring infrastructure, used properly."
              description="ChatSphere deliberately avoids microservice theatre. One well-structured Spring Boot monolith, one React client, and the right tool for each kind of state."
            />

            <ul className="mt-8 space-y-3.5">
              {guarantees.map((item) => (
                <li key={item} className="flex items-start gap-3 text-sm leading-relaxed text-mist-300">
                  <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full border border-online-400/25 bg-online-400/10 text-online-400">
                    <Check className="h-3 w-3" strokeWidth={2.5} aria-hidden="true" />
                  </span>
                  {item}
                </li>
              ))}
            </ul>

            <div className="mt-8 inline-flex flex-wrap items-center gap-2 rounded-xl border border-white/[0.07] bg-ink-900/60 px-4 py-3 text-xs text-mist-400">
              <span className="font-mono text-[11px] text-mist-300">React</span>
              <ArrowRight className="h-3 w-3 text-mist-500" aria-hidden="true" />
              <span className="font-mono text-[11px] text-mist-300">REST · STOMP</span>
              <ArrowRight className="h-3 w-3 text-mist-500" aria-hidden="true" />
              <span className="font-mono text-[11px] text-mist-300">Spring Boot</span>
              <ArrowRight className="h-3 w-3 text-mist-500" aria-hidden="true" />
              <span className="font-mono text-[11px] text-mist-300">Postgres · Redis · Kafka</span>
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            {stack.map((tech) => (
              <div
                key={tech.name}
                className="group flex items-center gap-3.5 rounded-2xl border border-white/[0.07] bg-ink-900/60 p-4 transition-colors hover:border-white/15 hover:bg-ink-850/80"
              >
                <span
                  className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border border-white/10 bg-gradient-to-br font-display text-sm font-semibold ${tech.tone}`}
                >
                  {tech.mark}
                </span>
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium text-mist-100">{tech.name}</p>
                  <p className="truncate text-xs text-mist-500">{tech.role}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
