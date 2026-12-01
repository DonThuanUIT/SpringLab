import { useEffect, useState } from 'react';

type Health =
  | { state: 'pending' }
  | { state: 'unavailable' }
  | { state: 'observed'; status: string; httpStatus: number };

type Lab = {
  id: string;
  title: string;
  priority: string;
  available: boolean;
  path: string;
};

async function getHealth(signal: AbortSignal): Promise<Health> {
  try {
    const response = await fetch('/actuator/health', { signal, cache: 'no-store' });
    const body: { status?: unknown } | null = await response.json();
    if (typeof body?.status === 'string' && body.status.trim()) {
      return { state: 'observed', status: body.status, httpStatus: response.status };
    }
  } catch {
    return { state: 'unavailable' };
  }
  return { state: 'unavailable' };
}

export function Overview() {
  const [health, setHealth] = useState<Health>({ state: 'pending' });
  const [labs, setLabs] = useState<Lab[]>([]);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;

    void getHealth(signal).then((result) => {
      if (!signal.aborted) setHealth(result);
    });

    async function loadCatalog() {
      try {
        const response = await fetch('/api/v1/labs', { signal, cache: 'no-store' });
        if (!response.ok) return;
        const result: Lab[] = await response.json();
        if (!signal.aborted && Array.isArray(result)) setLabs(result.filter((lab) => lab.id !== 'M00'));
      } catch {
        // The health panel still reports the real connection state when the catalog is unavailable.
      }
    }

    void loadCatalog();
    return () => controller.abort();
  }, [attempt]);

  const available = health.state === 'observed' && health.status === 'UP' && health.httpStatus === 200;
  const healthLabel = health.state === 'observed'
    ? health.status
    : health.state === 'pending'
      ? 'Đang kiểm tra…'
      : 'Không kết nối được';

  return (
    <div className="min-h-screen">
      <header className="border-b border-line bg-panel">
        <div className="mx-auto flex max-w-5xl items-center gap-3 px-5 py-4 sm:px-8">
          <span aria-hidden="true" className="rounded-md bg-primary/12 px-2 py-1 font-mono text-sm font-bold text-primary">SL</span>
          <span className="text-lg font-semibold tracking-tight">SpringLab</span>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-5 py-8 sm:px-8 sm:py-12">
        <h1 className="text-3xl font-semibold tracking-tight">Tổng quan</h1>
        <p className="mt-2 text-muted">Thực hành các cơ chế backend của Spring Boot trên máy local.</p>

        <section aria-labelledby="health-heading" className="mt-8 rounded-xl border border-line bg-panel p-5 sm:p-6">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 id="health-heading" className="text-lg font-semibold">Kết nối backend</h2>
              <p className="mt-1 font-mono text-sm text-muted">GET /actuator/health</p>
            </div>
            <button
              type="button"
              disabled={health.state === 'pending'}
              onClick={() => {
                setHealth({ state: 'pending' });
                setAttempt((value) => value + 1);
              }}
              className="rounded-lg border border-line px-4 py-2 text-sm font-medium hover:border-primary focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-primary disabled:cursor-wait disabled:opacity-60"
            >
              Kiểm tra lại
            </button>
          </div>
          <div role="status" className="mt-5 flex flex-wrap items-center gap-3">
            <span className={available ? 'font-semibold text-primary' : 'font-semibold'}>
              {healthLabel}
            </span>
            {health.state === 'observed' && (
              <span className="font-mono text-sm text-muted">HTTP {health.httpStatus}</span>
            )}
          </div>
        </section>

        {labs.length > 0 && (
          <section aria-labelledby="labs-heading" className="mt-8">
            <h2 id="labs-heading" className="mb-3 text-lg font-semibold">Các bài thực hành</h2>
            <ul className="divide-y divide-line rounded-xl border border-line bg-panel">
              {labs.map((lab) => (
                <li key={lab.id} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 px-5 py-3">
                  <span>{lab.title}</span>
                  <span className="text-sm text-muted">{lab.available ? 'Có sẵn' : 'Coming soon'}</span>
                </li>
              ))}
            </ul>
          </section>
        )}
      </main>
    </div>
  );
}
