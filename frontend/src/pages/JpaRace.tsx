import { useEffect, useState } from 'react';
import { LabHeader, Meta, Notice, Panel, RequestError, Source } from '../components/LabUi';
import { CodeBlock } from '../components/CodeBlock';
import { jsonPost, useRequest } from '../services/api';
import naiveCode from '../excerpts/JpaQueryService-naive.txt?raw';
import joinCode from '../excerpts/JpaQueryService-joinFetch.txt?raw';

type Dataset = { departmentCount: number; employeesPerDepartment: number; employeeCount: number };
type Strategy = { strategy: 'NAIVE' | 'JOIN_FETCH'; selectCount: number; durationMs: number; sqlStatements: string[]; sqlTruncated: boolean };
type Compare = { requestId: string; departmentCount: number; employeeCount: number; sameResult: boolean; naive: Strategy; optimized: Strategy };

const sizes = [10, 50, 100];
const number = new Intl.NumberFormat('vi-VN');
const millis = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 });
const label = { NAIVE: 'Lazy loading', JOIN_FETCH: 'LEFT JOIN FETCH' };

export function JpaRace() {
  const [size, setSize] = useState(10);
  const dataset = useRequest<Dataset>();
  const comparison = useRequest<Compare>();
  const datasetUrl = '/api/v1/labs/jpa/dataset';
  const { run: loadDataset } = dataset;
  useEffect(() => { void loadDataset(datasetUrl); }, [loadDataset]);
  const metadata = dataset.reply?.ok && typeof dataset.reply.data?.employeeCount === 'number' ? dataset.reply.data : null;
  const data = comparison.reply?.ok ? comparison.reply.data : null;
  const result = data?.naive && data.optimized ? data : null;
  const strategies = result ? [result.naive, result.optimized] : [];
  const axis = result ? Math.max(1, ...strategies.map((item) => item.selectCount)) : 1;

  return <>
    <LabHeader title="JPA Performance Race" section="Hibernate ORM"
      objective="Đo lượng SELECT khi lấy cùng dữ liệu bằng lazy loading và LEFT JOIN FETCH."
      scenario="Trang danh sách phòng ban cần hiển thị cả nhân viên. Duyệt từng collection lazy có thể phát sinh thêm SELECT." />
    <div className="lab-grid">
      <Panel title="Tập dữ liệu và phép đo">
        {metadata && <dl className="dataset">
          <div><dt>Phòng ban</dt><dd>{number.format(metadata.departmentCount)}</dd></div>
          <div><dt>Nhân viên</dt><dd>{number.format(metadata.employeeCount)}</dd></div>
          <div><dt>Người mỗi phòng</dt><dd>{number.format(metadata.employeesPerDepartment)}</dd></div>
        </dl>}
        {dataset.pending && <Notice>Đang tải tập dữ liệu…</Notice>}
        {dataset.reply && !metadata && <>
          {dataset.reply.ok ? <Notice tone="danger">Phản hồi thiếu metadata tập dữ liệu.</Notice> : <RequestError reply={dataset.reply} />}
          <button className="button" type="button" onClick={() => void loadDataset(datasetUrl)} disabled={dataset.pending}>Tải lại tập dữ liệu</button>
        </>}
        <fieldset disabled={comparison.pending || !metadata}>
          <legend className="field-label">Số phòng ban</legend>
          <div className="choices counts">{sizes.map((count) => <label key={count}>
            <input type="radio" name="department-count" value={count} checked={size === count}
              onChange={() => setSize(count)} /> {count}
          </label>)}</div>
        </fieldset>
        <button className="button primary" type="button" disabled={comparison.pending || !metadata}
          onClick={() => void comparison.run('/api/v1/labs/jpa/compare', jsonPost(JSON.stringify({ departmentCount: size })))}>
          {comparison.pending ? 'Đang so sánh…' : 'So sánh truy vấn'}
        </button>
      </Panel>
      <Panel title="SELECT đo được">
        {comparison.pending && <Notice>Đang đo hai chiến lược…</Notice>}
        {!comparison.pending && !comparison.reply && <Notice>Chọn cỡ mẫu và chạy phép đo.</Notice>}
        {comparison.reply && !comparison.reply.ok && <RequestError reply={comparison.reply}>Có thể chạy lại phép đo.</RequestError>}
        {comparison.reply?.ok && !result && <Notice tone="danger">Phản hồi thiếu kết quả so sánh.</Notice>}
        {result && comparison.reply && <>
          <Meta reply={comparison.reply} />
          <Notice tone={result.sameResult ? 'success' : 'warning'}>
            {result.sameResult ? 'DTO trùng khớp' : 'Cảnh báo: DTO khác nhau giữa hai chiến lược'} · {number.format(result.departmentCount)} phòng ban, {number.format(result.employeeCount)} nhân viên
          </Notice>
          <div className="chart" aria-label={'Số SELECT từ 0 đến ' + axis}>
            {strategies.map((item) => <div className="chart-row" key={item.strategy}>
              <div className="chart-label"><strong>{label[item.strategy]}</strong><span>{item.selectCount} SELECT · {millis.format(item.durationMs)} ms</span></div>
              <div className="chart-track" aria-hidden="true"><span className={item.strategy === 'JOIN_FETCH' ? 'join' : ''}
                style={{ width: (item.selectCount / axis * 100) + '%' }} /></div>
            </div>)}
            <div className="chart-axis" aria-hidden="true"><span>0</span><span>{axis} SELECT</span></div>
          </div>
        </>}
        <p className="footnote">StatementInspector đếm SELECT Hibernate đưa đến ORM boundary. Thời gian đo bao gồm transaction và ánh xạ DTO, có thể đổi theo warm-up và điều kiện chạy.</p>
      </Panel>
    </div>
    {result && <Panel title="SQL Hibernate ghi nhận">
      {strategies.map((item) => <details className="sql-disclosure" key={item.strategy}>
        <summary>{label[item.strategy]} · {item.sqlStatements.length} mẫu{item.sqlTruncated ? ' · Đã cắt bớt' : ' · Không cắt bớt'}</summary>
        {item.sqlStatements.length > 0
          ? <CodeBlock language="sql" label="SQL quan sát được" code={item.sqlStatements.join('\n\n')} />
          : <p className="muted">Không có câu SQL trong phản hồi.</p>}
      </details>)}
    </Panel>}
    <Source excerpts={[
      { fileName: 'JpaQueryService.java', method: 'naive', code: naiveCode },
      { fileName: 'JpaQueryService.java', method: 'joinFetch', code: joinCode },
    ]} />
    <Panel title="Vì sao số SELECT thay đổi?">
      <p>Lazy loading lấy danh sách phòng ban trước, rồi khởi tạo collection nhân viên khi ánh xạ từng DTO. LEFT JOIN FETCH tải collection cùng phòng ban trong truy vấn ban đầu.</p>
      <p><strong>Ghi nhớ</strong> Dùng số SELECT để giải thích N+1 và so sánh đầy đủ nội dung DTO. Độ trễ có thể thay đổi giữa các lần chạy.</p>
    </Panel>
  </>;
}
