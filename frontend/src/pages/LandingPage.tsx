import { Link } from 'react-router-dom';
import { ArrowLeft, ArrowRight } from 'lucide-react';
import { GitHubIcon } from '@/components/ui/GitHubIcon';
import { LandingNavbar } from '@/components/landing/LandingNavbar';
import { Hero } from '@/components/landing/Hero';
import { Features } from '@/components/landing/Features';
import { TechStack } from '@/components/landing/TechStack';
import { Roadmap } from '@/components/landing/Roadmap';
import { CTASection } from '@/components/landing/CTASection';
import { Footer } from '@/components/landing/Footer';
import { buttonStyles } from '@/components/ui/buttonStyles';
import { GITHUB_REPO_URL } from '@/lib/constants';

export function LandingPage() {
  return (
    <div className="min-h-dvh overflow-x-clip bg-ink-950">
      <a
        href="#main"
        className="sr-only z-[60] rounded-lg bg-brand-600 px-4 py-2 text-sm font-medium text-white focus:not-sr-only focus:fixed focus:left-4 focus:top-4"
      >
        Skip to content
      </a>

      <LandingNavbar />

      <main id="main">
        <Hero />
        <Features />
        <TechStack />
        <Roadmap />
        <CTASection />
      </main>

      <Footer />

      <div className="fixed bottom-4 right-4 z-40 flex items-center gap-2 md:hidden">
        <a
          href={GITHUB_REPO_URL}
          target="_blank"
          rel="noreferrer noopener"
          className="flex h-10 w-10 items-center justify-center rounded-xl border border-white/10 bg-ink-800/95 text-mist-300 shadow-card backdrop-blur"
          aria-label="GitHub repository"
        >
          <GitHubIcon className="h-4 w-4" />
        </a>
        <Link
          to="/app"
          className={buttonStyles('primary', 'sm', 'shadow-card')}
          aria-label="Open the app"
        >
          Demo
          <ArrowRight className="h-3.5 w-3.5" />
        </Link>
      </div>

      <div className="sr-only">
        <Link to="/login">
          <ArrowLeft className="h-4 w-4" /> Sign in
        </Link>
      </div>
    </div>
  );
}
