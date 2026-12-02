import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api } from '@/lib/api/client';

afterEach(() => {
  vi.unstubAllGlobals();
});

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  });
}

describe('api client', () => {
  it('calls the frozen /api/v1 base path and includes credentials', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ status: 'UP', service: 'chatsphere-api' }));
    vi.stubGlobal('fetch', fetchMock);

    const result = await api.get<{ status: string }>('/health');

    expect(result.status).toBe('UP');
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/health',
      expect.objectContaining({ method: 'GET', credentials: 'include' }),
    );
  });

  it('serialises JSON request bodies', async () => {
    // A browser that already bootstrapped CSRF has the readable token cookie.
    document.cookie = 'XSRF-TOKEN=test-token; path=/';
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);

    await api.post('/example', { email: 'maya@example.com' });

    const init = fetchMock.mock.calls[0]?.[1] as RequestInit;
    expect(init.method).toBe('POST');
    expect(init.body).toBe(JSON.stringify({ email: 'maya@example.com' }));
    expect(new Headers(init.headers).get('Content-Type')).toBe('application/json');
  });

  it('turns ProblemDetail responses into ApiError with field errors', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse(
          {
            type: 'https://errors.chatsphere.dev/validation',
            title: 'Validation failed',
            status: 400,
            detail: 'One or more fields are invalid.',
            traceId: 'abc123',
            errors: [{ field: 'email', message: 'must be a well-formed email address' }],
          },
          400,
        ),
      ),
    );

    const error = await api.post('/register', {}).catch((caught: unknown) => caught);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 400,
      title: 'Validation failed',
      traceId: 'abc123',
      fieldErrors: { email: 'must be a well-formed email address' },
    });
  });

  it('falls back to status text when the error body is not JSON', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(new Response('gateway html', { status: 502, statusText: 'Bad Gateway' })),
    );

    await expect(api.get('/health')).rejects.toMatchObject({ status: 502, title: 'Bad Gateway' });
  });
});
