import { Component } from 'react';
import type { ErrorInfo, ReactNode } from 'react';
import { Logo } from '@/components/ui/Logo';
import { buttonStyles } from '@/components/ui/buttonStyles';

interface Props {
  children: ReactNode;
}

interface State {
  error: Error | null;
}

export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('ChatSphere UI error', error, info.componentStack);
  }

  render() {
    if (this.state.error) {
      return (
        <div className="flex min-h-dvh flex-col items-center justify-center gap-5 bg-ink-950 px-6 text-center">
          <Logo size={36} />
          <div>
            <h1 className="font-display text-2xl font-semibold text-white">The interface crashed</h1>
            <p className="mt-2 max-w-md text-sm leading-relaxed text-mist-400">
              An unexpected rendering error occurred. Reloading usually resolves it; if not, the
              details are in the browser console.
            </p>
          </div>
          <button
            type="button"
            onClick={() => window.location.reload()}
            className={buttonStyles('primary', 'md')}
          >
            Reload ChatSphere
          </button>
        </div>
      );
    }

    return this.props.children;
  }
}
