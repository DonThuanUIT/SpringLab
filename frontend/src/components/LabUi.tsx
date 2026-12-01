import { useState, type ReactNode } from 'react';
import type { Problem, Reply } from '../services/api';

export function LabHeader({ title, section, objective, scenario }: {
  title: string; section: string; objective: string; scenario: string;
}) {
  return <header className="lab-heading">
    <p className="eyebrow">{section}</p>
    <h1>{title}</h1>
    <p className="lede">{objective}</p>
    <p className="scenario"><strong>Tình huống</strong> {scenario}</p>
  </header>;
}

export function Panel({ title, children, className = '' }: { title: string; children: ReactNode; className?: string }) {
  return <section className={'panel ' + className}><h2>{title}</h2>{children}</section>;
}

export function Notice({ children, tone = '' }: { children: ReactNode; tone?: 'danger' | 'success' | 'warning' | '' }) {
  return <p role={tone === 'danger' ? 'alert' : 'status'} className={'notice ' + tone}>{children}</p>;
}

export function Meta({ reply }: { reply: Reply<unknown> }) {
  const contentType = reply.headers.get('Content-Type');
  const protocol = [
    reply.headers.get('Allow') && 'Allow ' + reply.headers.get('Allow'),
    reply.headers.get('Accept') && 'Accept ' + reply.headers.get('Accept'),
  ].filter(Boolean);

  return <div className="evidence-meta">
    {reply.status !== null && <strong className={'status ' + (reply.ok ? 'success' : 'danger')}>HTTP {reply.status}</strong>}
    {contentType && <code>{contentType}</code>}
    {protocol.map((header) => <code key={header}>{header}</code>)}
    {reply.requestId && <code className="request-id">Request ID {reply.requestId}</code>}
  </div>;
}

export function RequestError({ reply, children }: { reply: Reply<unknown>; children?: ReactNode }) {
  const problem = reply.data as Problem | null;
  const conflict = problem?.type?.endsWith('transaction-busy') ? 'Lab đang bận. '
    : problem?.type?.endsWith('transaction-insufficient-funds') ? 'Không đủ số dư. ' : '';
  return <>
    <Notice tone="danger">{conflict}{reply.issue ?? problem?.detail ?? 'Không thể hoàn thành yêu cầu.'} {children}</Notice>
    <Meta reply={reply} />
  </>;
}

export function CodeBlock({ label, code, wrap = false }: { label: string; code: string; wrap?: boolean }) {
  const [copy, setCopy] = useState('');
  return <div className="code-block">
    <div className="code-heading"><span>{label}</span>
      <button className="button small" type="button" onClick={async () => {
        try { await navigator.clipboard.writeText(code); setCopy('Đã sao chép'); }
        catch { setCopy('Không thể sao chép'); }
      }}>Sao chép</button>
    </div>
    {copy && <span className="copy-status" role="status">{copy}</span>}
    <pre tabIndex={0} className={wrap ? 'wrap' : ''}><code>{code}</code></pre>
  </div>;
}

export function Source({ excerpts }: { excerpts: { label: string; code: string }[] }) {
  const [selected, setSelected] = useState(0);
  return <Panel title="Mã nguồn đối chiếu">
    {excerpts.length > 1 && <div className="segmented" aria-label="Đoạn mã nguồn">
      {excerpts.map(({ label }, index) =>
        <button type="button" key={label} aria-pressed={selected === index}
          onClick={() => setSelected(index)}>{label.split(' · ').at(-1)}</button>)}
    </div>}
    <CodeBlock key={selected} {...excerpts[selected]} />
  </Panel>;
}

export function Events({ events }: { events: { stage: string; detail: ReactNode }[] }) {
  return <ol className="events">{events.map(({ stage, detail }, index) =>
    <li key={stage + index}><code>{stage}</code><span>{detail}</span></li>)}</ol>;
}
