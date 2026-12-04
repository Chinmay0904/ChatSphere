/** Field-level error returned by the backend's ProblemDetail `errors` array. */
export interface FieldError {
  field: string;
  message: string;
}

interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  traceId?: string;
  errors?: FieldError[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly title: string;
  readonly detail: string;
  readonly problemType: string;
  readonly traceId?: string;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? `Request failed with status ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.title = problem.title ?? 'Request failed';
    this.detail = problem.detail ?? this.message;
    this.problemType = problem.type ?? '';
    this.traceId = problem.traceId;
    this.fieldErrors = Object.fromEntries(
      (problem.errors ?? []).map((error) => [error.field, error.message]),
    );
  }

  /** Session/CSRF failures the UI can distinguish from ordinary validation errors. */
  get isCsrfFailure(): boolean {
    return this.status === 403 && this.problemType.endsWith('/forbidden');
  }

  get isSuspended(): boolean {
    return this.status === 403 && this.problemType.endsWith('/account-suspended');
  }
}

const API_BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? '/api/v1';

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS']);

function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null;

  const match = document.cookie
    .split('; ')
    .find((entry) => entry.startsWith(`${name}=`));

  return match ? decodeURIComponent(match.slice(name.length + 1)) : null;
}

/**
 * Cookie-based CSRF: the token is readable from XSRF-TOKEN and echoed in X-XSRF-TOKEN.
 * A browser that has never talked to the API first calls the public bootstrap endpoint.
 */
async function ensureCsrfToken(): Promise<string | null> {
  const existing = readCookie(CSRF_COOKIE);
  if (existing) return existing;

  await fetch(`${API_BASE_URL}/auth/csrf`, {
    credentials: 'include',
    headers: { Accept: 'application/json' },
  });

  return readCookie(CSRF_COOKIE);
}

async function parseProblem(response: Response): Promise<ProblemDetail> {
  try {
    return (await response.json()) as ProblemDetail;
  } catch {
    return { title: response.statusText, status: response.status };
  }
}

async function send(path: string, init: RequestInit): Promise<Response> {
  const method = (init.method ?? 'GET').toUpperCase();
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json');

  if (init.body && !headers.has('Content-Type') && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }

  if (!SAFE_METHODS.has(method)) {
    const token = await ensureCsrfToken();
    if (token) headers.set(CSRF_HEADER, token);
  }

  return fetch(`${API_BASE_URL}${path}`, {
    ...init,
    method,
    headers,
    credentials: 'include',
  });
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response = await send(path, init);

  // A stale/missing token after a long idle period: refresh it and retry exactly once.
  if (response.status === 403) {
    const problem = await parseProblem(response);
    if (problem.type?.endsWith('/forbidden')) {
      document.cookie = `${CSRF_COOKIE}=; Max-Age=0; path=/`;
      response = await send(path, init);
    } else {
      throw new ApiError(403, problem);
    }
  }

  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

/** Typed REST client for the API contract. Session state lives in an HttpOnly cookie. */
export const api = {
  get: <T>(path: string, signal?: AbortSignal) => request<T>(path, { method: 'GET', signal }),
  post: <T>(path: string, body?: unknown, signal?: AbortSignal) =>
    request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body), signal }),
  put: <T>(path: string, body?: unknown, signal?: AbortSignal) =>
    request<T>(path, { method: 'PUT', body: body === undefined ? undefined : JSON.stringify(body), signal }),
  patch: <T>(path: string, body?: unknown, signal?: AbortSignal) =>
    request<T>(path, { method: 'PATCH', body: body === undefined ? undefined : JSON.stringify(body), signal }),
  delete: <T>(path: string, signal?: AbortSignal) => request<T>(path, { method: 'DELETE', signal }),
  postForm: <T>(path: string, body: FormData) => request<T>(path, { method: 'POST', body }),
};

export { API_BASE_URL, CSRF_COOKIE, CSRF_HEADER };
