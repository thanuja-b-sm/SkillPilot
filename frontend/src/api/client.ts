/**
 * SkillPilot Centralized API Client
 *
 * Implements authoritative HTTP communication, error normalization matching the backend
 * ErrorResponse contract ({ timestamp, status, code, error, message, path, details }),
 * and Bearer token management.
 */

export interface BackendErrorPayload {
  timestamp?: string;
  status?: number;
  code?: string;
  error?: string;
  message?: string;
  path?: string;
  details?: unknown;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly path?: string;
  readonly details?: unknown;

  constructor(
    message: string,
    status: number,
    code: string = 'API_ERROR',
    path?: string,
    details?: unknown
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.path = path;
    this.details = details;
  }

  isUnauthorized(): boolean {
    return this.status === 401;
  }

  isForbidden(): boolean {
    return this.status === 403;
  }

  isNotFound(): boolean {
    return this.status === 404;
  }

  isConflict(): boolean {
    return this.status === 409;
  }

  isValidationError(): boolean {
    return this.status === 400 || this.code === 'VALIDATION_ERROR';
  }
}

type UnauthorizedHandler = () => void;
const unauthorizedHandlers: Set<UnauthorizedHandler> = new Set();

export function onUnauthorized(handler: UnauthorizedHandler): () => void {
  unauthorizedHandlers.add(handler);
  return () => unauthorizedHandlers.delete(handler);
}

function notifyUnauthorized(): void {
  unauthorizedHandlers.forEach(handler => {
    try {
      handler();
    } catch (err) {
      console.warn('Error in unauthorized handler:', err);
    }
  });
}

const TOKEN_KEY = 'skillpilot_token';

export function getStoredToken(): string | null {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token: string | null): void {
  if (typeof window === 'undefined') return;
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

async function executeRequest<T>(
  endpoint: string,
  init: RequestInit = {}
): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(init.headers as Record<string, string> | undefined)
  };

  if (token && !headers['Authorization']) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  let response: Response;
  try {
    response = await fetch(endpoint, {
      ...init,
      headers
    });
  } catch (err) {
    throw new ApiError(
      err instanceof Error ? err.message : 'Network request failed',
      0,
      'NETWORK_ERROR',
      endpoint
    );
  }

  if (!response.ok) {
    let payload: BackendErrorPayload | null = null;
    try {
      payload = await response.json();
    } catch {
      // not JSON
    }

    const status = response.status;
    const message = payload?.message || `Request failed with status ${status}`;
    const code = payload?.code || (status === 401 ? 'UNAUTHORIZED' : status === 403 ? 'FORBIDDEN' : status === 404 ? 'RESOURCE_NOT_FOUND' : 'API_ERROR');
    const path = payload?.path || endpoint;
    const details = payload?.details;

    if (status === 401 && token) {
      notifyUnauthorized();
    }

    throw new ApiError(message, status, code, path, details);
  }

  // 204 No Content
  if (response.status === 204) {
    return {} as T;
  }

  const text = await response.text();
  if (!text || !text.trim()) {
    return {} as T;
  }

  try {
    return JSON.parse(text) as T;
  } catch {
    return text as unknown as T;
  }
}

export const apiClient = {
  get: <T>(endpoint: string, init?: RequestInit): Promise<T> =>
    executeRequest<T>(endpoint, { ...init, method: 'GET' }),

  post: <T>(endpoint: string, body?: unknown, init?: RequestInit): Promise<T> =>
    executeRequest<T>(endpoint, {
      ...init,
      method: 'POST',
      body: body !== undefined ? JSON.stringify(body) : undefined
    }),

  postText: <T>(endpoint: string, body: string, init?: RequestInit): Promise<T> =>
    executeRequest<T>(endpoint, {
      ...init,
      method: 'POST',
      headers: {
        'Content-Type': 'text/plain;charset=UTF-8',
        ...(init?.headers as Record<string, string> | undefined)
      },
      body
    }),

  put: <T>(endpoint: string, body?: unknown, init?: RequestInit): Promise<T> =>
    executeRequest<T>(endpoint, {
      ...init,
      method: 'PUT',
      body: body !== undefined ? JSON.stringify(body) : undefined
    }),

  delete: <T>(endpoint: string, init?: RequestInit): Promise<T> =>
    executeRequest<T>(endpoint, { ...init, method: 'DELETE' }),

  downloadFile: async (endpoint: string, fallbackFilename: string): Promise<void> => {
    const token = getStoredToken();
    const headers: Record<string, string> = {};
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    let response: Response;
    try {
      response = await fetch(endpoint, { method: 'GET', headers });
    } catch (err) {
      throw new ApiError(
        err instanceof Error ? err.message : 'Download request failed',
        0,
        'NETWORK_ERROR',
        endpoint
      );
    }

    if (!response.ok) {
      let payload: BackendErrorPayload | null = null;
      try {
        payload = await response.json();
      } catch {
        // ignore non-JSON error body
      }
      const status = response.status;
      if (status === 401 && token) {
        notifyUnauthorized();
      }
      throw new ApiError(
        payload?.message || `Download failed with status ${status}`,
        status,
        payload?.code || 'DOWNLOAD_ERROR',
        payload?.path || endpoint,
        payload?.details
      );
    }

    const blob = await response.blob();
    const disposition = response.headers.get('content-disposition');
    const match = disposition?.match(/filename="?([^";]+)"?/i);
    const filename = match?.[1] || fallbackFilename;
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  }
};
