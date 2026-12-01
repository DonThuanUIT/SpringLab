import { Link } from 'react-router-dom';
import { Notice, Panel } from '../components/LabUi';

export type Lab = { id: string; title: string; priority: string; available: boolean; path: string };
export const labNotes: Record<string, { topic: string; icon: string; summary: string }> = {
  M02: { topic: 'Spring MVC', icon: '↳', summary: 'Gửi JSON đến Spring MVC và xem request dừng ở bước nào.' },
  M03: { topic: 'Transactions', icon: '⇄', summary: 'Gây lỗi sau khi trừ tiền để quan sát commit độc lập và rollback.' },
  M04: { topic: 'Hibernate ORM', icon: '▤', summary: 'Đối chiếu N+1 với JOIN FETCH bằng SQL Hibernate ghi nhận.' },
};

export function Overview({ labs, pending, catalogFailed, retry }: {
  labs: Lab[]; pending: boolean; catalogFailed: boolean; retry: () => void;
}) {
  const experiments = labs.filter((lab) => lab.id in labNotes);
  const upcoming = labs.filter((lab) => lab.priority === 'P1' || lab.priority === 'P2');

  return <>
    <section className="hero">
      <div className="hero-copy">
        <p className="eyebrow">Phòng thí nghiệm Spring Boot</p>
        <h1>Từ request đến<br /><span>bằng chứng.</span></h1>
        <p className="lede">Chạy thí nghiệm với Spring Boot, xem dữ liệu backend trả về và giải thích vì sao kết quả thay đổi.</p>
        <a className="button primary" href="#experiments">Khám phá thí nghiệm <span aria-hidden="true">↘</span></a>
      </div>
      <div className="topology" aria-label="Luồng kiến trúc từ trình duyệt qua Spring MVC đến H2">
        <div className="topology-node"><span>01</span><strong>Trình duyệt</strong><code>HTTP / JSON</code></div>
        <span className="topology-line" aria-hidden="true" />
        <div className="topology-node active"><span>02</span><strong>Spring Boot</strong><code>MVC · JPA</code></div>
        <span className="topology-line" aria-hidden="true" />
        <div className="topology-node"><span>03</span><strong>H2</strong><code>Dataset mô phỏng</code></div>
      </div>
    </section>

    <section id="experiments" className="overview-experiments" aria-labelledby="experiments-heading">
      <div className="section-heading">
        <div><p className="eyebrow">Thực hành</p><h2 id="experiments-heading">Chọn thí nghiệm</h2></div>
      </div>
      {pending && <Notice>Đang tải danh sách thí nghiệm…</Notice>}
      {catalogFailed && <Notice tone="danger">Chưa tải được danh sách từ backend.{' '}
        <button className="button small" type="button" onClick={retry} disabled={pending}>Thử lại</button>
      </Notice>}
      {!pending && !catalogFailed && experiments.length === 0 && <Notice>Chưa có thí nghiệm nào trong danh sách.</Notice>}
      <div className="lab-cards">{experiments.map((lab) => {
        const note = labNotes[lab.id];
        return <article className="lab-card" key={lab.id}>
          <div className="card-top"><span aria-hidden="true" className="lab-icon">{note.icon}</span><code>{note.topic}</code></div>
          <h3>{lab.title}</h3><p>{note.summary}</p>
          {lab.available ? <Link className="lab-link" to={lab.path}>Mở thí nghiệm <span aria-hidden="true">↗</span></Link>
            : <span className="muted">Coming soon</span>}
        </article>;
      })}</div>
    </section>

    {upcoming.length > 0 && <Panel title="Đang chuẩn bị" className="upcoming">
      <ul>{upcoming.map((lab) => <li key={lab.id} aria-disabled="true"><span>{lab.title}</span><span>Coming soon</span></li>)}</ul>
    </Panel>}
  </>;
}
