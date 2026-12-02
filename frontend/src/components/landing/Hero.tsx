import { ArrowRight, MessageSquare, Play, Sparkles } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge } from '@/components/ui/Badge';
import { buttonStyles } from '@/components/ui/buttonStyles';
import { ProductPreview } from '@/components/landing/ProductPreview';

const metrics = [
  { value: '1', label: 'direct thread per user pair' },
  { value: '4,000', label: 'characters per message' },
  { value: '0', label: 'duplicate sends tolerated' },
];

export function Hero() {
  return (
    <section className="relative overflow-hidden pb-16 pt-14 sm:pb-24 sm:pt-20" id="preview">
      <div className="pointer-events-none absolute inset-x-0 top-0 h-[44rem] glow-violet" aria-hidden="true" />
      <div className="pointer-events-none absolute inset-0 bg-grid opacity-60" aria-hidden="true" />
      <div className="pointer-events-none absolute right-0 top-48 hidden h-96 w-96 glow-cyan lg:block" aria-hidden="true" />

      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="mx-auto max-w-3xl text-center">
          <div className="animate-fade-in">
            <Badge tone="brand" className="gap-2 px-3 py-1" dot>
              <Sparkles className="h-3 w-3" aria-hidden="true" />
              Phase 3 direct messaging is live
            </Badge>
          </div>

          <h1 className="mt-6 text-balance font-display text-[2.6rem] font-semibold leading-[1.04] tracking-[-0.035em] text-white sm:text-6xl lg:text-[4.25rem]">
            Conversations that move at the <span className="text-gradient">speed of your team</span>
          </h1>

          <p className="mx-auto mt-6 max-w-2xl text-pretty text-[15px] leading-relaxed text-mist-400 sm:text-lg">
            ChatSphere is a messaging platform built like production software — real accounts,
            direct conversations, durable history in PostgreSQL, and sends that are safe to retry.
          </p>

          <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
            <Link to="/register" className={buttonStyles('primary', 'lg', 'group w-full sm:w-auto')}>
              Get started free
              <ArrowRight className="h-4 w-4 transition-transform group-hover:translate-x-0.5" />
            </Link>
            <Link to="/app" className={buttonStyles('secondary', 'lg', 'w-full sm:w-auto')}>
              <Play className="h-4 w-4" aria-hidden="true" />
              Open the app
            </Link>
          </div>

          <div className="mt-5 flex flex-wrap items-center justify-center gap-x-5 gap-y-2 text-xs text-mist-500">
            <span className="inline-flex items-center gap-1.5">
              <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
              No credit card
            </span>
            <span className="hidden h-1 w-1 rounded-full bg-ink-600 sm:block" aria-hidden="true" />
            <span>Typed API contracts</span>
            <span className="hidden h-1 w-1 rounded-full bg-ink-600 sm:block" aria-hidden="true" />
            <span>Open-source portfolio build</span>
          </div>
        </div>

        <ProductPreview />

        <dl className="mx-auto mt-14 grid max-w-3xl grid-cols-1 gap-6 border-t border-white/[0.06] pt-8 sm:grid-cols-3">
          {metrics.map((metric) => (
            <div key={metric.label} className="text-center">
              <dt className="sr-only">{metric.label}</dt>
              <dd>
                <span className="block font-display text-2xl font-semibold tracking-tight text-white">
                  {metric.value}
                </span>
                <span className="mt-1 block text-xs text-mist-500">{metric.label}</span>
              </dd>
            </div>
          ))}
        </dl>
      </div>
    </section>
  );
}
