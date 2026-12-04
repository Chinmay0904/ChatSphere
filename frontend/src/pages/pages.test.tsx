import type { ReactNode } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '@/components/ui/Toast';
import { DashboardPage } from '@/pages/DashboardPage';
import { LandingPage } from '@/pages/LandingPage';
import { LoginPage } from '@/pages/LoginPage';
import { NotFoundPage } from '@/pages/NotFoundPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { SettingsPage } from '@/pages/SettingsPage';

function renderPage(ui: ReactNode, route = '/') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 } },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[route]}>{ui}</MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.stubGlobal(
    'fetch',
    vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input);

      if (url.includes('/conversations')) {
        return Promise.resolve(
          new Response(JSON.stringify([]), {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }

      return Promise.resolve(
        new Response(
          JSON.stringify({
            status: 'UP',
            service: 'chatsphere-api',
            version: '0.1.0',
            timestamp: new Date().toISOString(),
            database: 'UP',
            uptimeSeconds: 1,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      );
    }),
  );
});

describe('Application pages render', () => {
  it('renders the landing hero and product preview', () => {
    renderPage(<LandingPage />);
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Conversations that move');
    expect(screen.getByText('Realtime, groups and attachments are live')).toBeInTheDocument();
    const appLinks = screen.getAllByRole('link', { name: /Open the app/ });
    expect(appLinks.length).toBeGreaterThan(0);
    expect(appLinks.every((link) => link.getAttribute('href') === '/app')).toBe(true);
  });

  it('renders the login form fields', () => {
    renderPage(<LoginPage />, '/login');
    expect(screen.getByRole('heading', { name: 'Sign in to ChatSphere' })).toBeInTheDocument();
    expect(screen.getByLabelText('Email or username')).toBeInTheDocument();
    expect(screen.getByLabelText('Password')).toBeInTheDocument();
  });

  it('renders the registration form fields', () => {
    renderPage(<RegisterPage />, '/register');
    expect(screen.getByRole('heading', { name: 'Create your account' })).toBeInTheDocument();
    expect(screen.getByLabelText('Full name')).toBeInTheDocument();
    expect(screen.getByLabelText('Username')).toBeInTheDocument();
    expect(screen.getByLabelText('Confirm password')).toBeInTheDocument();
  });

  it('renders the dashboard conversation list', async () => {
    renderPage(<DashboardPage />, '/app');
    expect(screen.getByRole('heading', { name: 'Messages' })).toBeInTheDocument();
    expect(await screen.findByText('No conversations yet')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Start a conversation/ })).toBeInTheDocument();
  });

  it('renders the settings page', () => {
    renderPage(<SettingsPage />, '/app/settings');
    expect(screen.getByRole('heading', { level: 1, name: 'Settings' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Profile' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Danger zone' })).toBeInTheDocument();
  });

  it('renders a helpful 404 page', () => {
    renderPage(<NotFoundPage />, '/does-not-exist');
    expect(screen.getByRole('heading', { name: /doesn’t exist/ })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Back to home/ })).toHaveAttribute('href', '/');
  });
});
