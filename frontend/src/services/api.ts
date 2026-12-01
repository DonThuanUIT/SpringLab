import { useCallback, useContext, useEffect, useRef, useState } from 'react';
import { LabSession } from './session';

export type Reply<T> = {
  status: number | null;
  headers: Headers;
  requestId: string | null;
  ok: boolean;
  data: T | null;
  raw: string;
  issue: string | null;
};

export type Problem = { type?: string; detail?: string; errors?: Record<string, string[]> };

export const jsonPost = (raw: string): RequestInit => ({
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: raw,
});

async function request<T>(path: string, init: RequestInit, signal: AbortSignal): Promise<Reply<T>> {
  let response: Response;
  try {
    response = await fetch(path, { ...init, cache: 'no-store', credentials: 'same-origin', signal });
  } catch {
    return { status: null, headers: new Headers(), requestId: null, ok: false, data: null, raw: '',
      issue: 'Không kết nối được với backend.' };
  }

  const base = {
    status: response.status,
    headers: response.headers,
    requestId: response.headers.get('X-Request-Id'),
  };
  let raw = '';
  try {
    raw = await response.text();
    const data: unknown = JSON.parse(raw);
    if (data === null || typeof data !== 'object') throw new Error('Expected a JSON object or array');
    return { ...base, ok: response.ok, data: data as T, raw, issue: null };
  } catch {
    return { ...base, ok: false, data: null, raw,
      issue: 'Backend hoặc proxy trả về phản hồi không đọc được dưới dạng JSON.' };
  }
}

export function useRequest<T>() {
  const session = useContext(LabSession);
  const active = useRef<AbortController | null>(null);
  const [pending, setPending] = useState(false);
  const [reply, setReply] = useState<Reply<T> | null>(null);

  useEffect(() => () => {
    active.current?.abort();
    active.current = null;
  }, []);

  const run = useCallback(async (path: string, init: RequestInit = {}) => {
    if (active.current) return null;
    const controller = new AbortController();
    active.current = controller;
    setPending(true);
    setReply(null);

    const labRequest = path.startsWith('/api/v1/labs/');
    const headers = new Headers(init.headers);
    if (labRequest && init.method === 'POST' && session.mode === 'seminar' && session.csrfToken) {
      headers.set('X-SpringLab-CSRF', session.csrfToken);
    }
    const result = await request<T>(path, { ...init, headers }, controller.signal);
    if (controller.signal.aborted) return null;
    active.current = null;
    setReply(result);
    setPending(false);
    const problem = result.data as Problem | null;
    if (labRequest && session.mode === 'seminar' &&
        (problem?.type === 'urn:springlab:problem:session-required' ||
         problem?.type === 'urn:springlab:problem:csrf')) {
      session.onExpired();
    }
    return result;
  }, [session]);

  return { run, pending, reply };
}
