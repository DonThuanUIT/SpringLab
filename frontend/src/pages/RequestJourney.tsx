import { useState } from 'react';
import { Events, LabHeader, Meta, Notice, Panel, RequestError, Source } from '../components/LabUi';
import { CodeBlock } from '../components/CodeBlock';
import { jsonPost, useRequest, type Problem } from '../services/api';
import controllerCode from '../excerpts/RequestJourneyController.txt?raw';
import adviceCode from '../excerpts/ApiProblemAdvice.txt?raw';

const presets = [
  { label: 'Hợp lệ', raw: '{\n  "productId": 1,\n  "quantity": 2,\n  "customerName": "Demo"\n}' },
  { label: 'Số lượng âm', raw: '{\n  "productId": 1,\n  "quantity": -5,\n  "customerName": "Demo"\n}' },
  { label: 'Tên trống', raw: '{\n  "productId": 1,\n  "quantity": 2,\n  "customerName": ""\n}' },
  { label: 'JSON lỗi', raw: '{\n  "productId": 1,\n  "quantity":' },
];

type OrderReply = Problem & { accepted?: boolean; trace?: { stage: string; elapsedMs: number }[] };
const milliseconds = new Intl.NumberFormat('vi-VN', { maximumSignificantDigits: 4 });

export function RequestJourney() {
  const [raw, setRaw] = useState(presets[0].raw);
  const { run, pending, reply } = useRequest<OrderReply>();
  const mediaType = reply?.headers.get('Content-Type')?.split(';')[0].trim().toLowerCase();
  const responseLanguage = mediaType === 'application/json' || mediaType?.endsWith('+json') ? 'json' : 'text';
  const events = reply?.data?.trace;
  const fieldErrors = reply?.data?.errors;
  const evidence = Array.isArray(events) ? events.map((event) => ({
    stage: event.stage, detail: milliseconds.format(event.elapsedMs) + ' ms',
  })) : [];

  return <>
    <LabHeader title="Request Journey" section="Spring MVC"
      objective="Theo dõi một HTTP request qua Spring MVC và tìm bước dừng khi input sai."
      scenario="API nhận đơn hàng mẫu. Thử sửa JSON để phân biệt lỗi đọc body và lỗi Bean Validation." />
    <div className="lab-grid">
      <Panel title="HTTP request">
        <code className="endpoint">POST /api/v1/labs/rest/orders</code>
        <form onSubmit={(event) => {
          event.preventDefault();
          void run('/api/v1/labs/rest/orders', jsonPost(raw));
        }}>
          <div className="segmented" aria-label="Mẫu request">{presets.map((preset) =>
            <button type="button" key={preset.label} disabled={pending} aria-pressed={raw === preset.raw}
              onClick={() => setRaw(preset.raw)}>{preset.label}</button>)}</div>
          <label className="field-label" htmlFor="order-json">Request body</label>
          <textarea id="order-json" value={raw} rows={7} spellCheck={false} disabled={pending}
            onChange={(event) => setRaw(event.target.value)} />
          <button className="button primary" type="submit" disabled={pending}>{pending ? 'Đang gửi…' : 'Gửi request'}</button>
        </form>
      </Panel>
      <Panel title="Phản hồi backend">
        {pending && <Notice>Đang chờ phản hồi…</Notice>}
        {!pending && !reply && <Notice>Gửi request để xem HTTP status và trace.</Notice>}
        {reply && <>
          {reply.ok ? <><Meta reply={reply} />
            {reply.data?.accepted && <Notice tone="success">Dữ liệu hợp lệ và được xử lý trong bộ nhớ.</Notice>}</>
            : <RequestError reply={reply}>Sửa nội dung hoặc gửi lại request.</RequestError>}
          {fieldErrors && <ul className="field-errors" aria-label="Lỗi theo trường">{Object.entries(fieldErrors).map(([field, messages]) =>
            <li key={field}><code>{field}</code> {messages.join(' · ')}</li>)}</ul>}
          <h3>Trace quan sát được</h3>
          {evidence.length ? <Events events={evidence} /> : <p className="muted">Phản hồi này không có trace.</p>}
          <p className="footnote">Thời gian tính từ lúc trace filter bắt đầu đến từng sự kiện. Độ trễ toàn bộ HTTP request nằm ngoài phép đo.</p>
        </>}
      </Panel>
    </div>
    {reply?.raw && <Panel title="Nội dung phản hồi"><CodeBlock language={responseLanguage} label="Response body thực tế" code={reply.raw} wrap /></Panel>}
    <Source excerpts={[
      { fileName: 'RequestJourneyController.java', method: 'accept', code: controllerCode },
      { fileName: 'ApiProblemAdvice.java', method: 'handleMethodArgumentNotValid', code: adviceCode },
    ]} />
    <Panel title="Vì sao kết quả khác nhau?">
      <p>MVC chọn handler trước khi đọc và xác thực đối số. Khi body không đọc được hoặc Bean Validation từ chối, Spring chuyển sang xử lý lỗi trước khi vào controller.</p>
      <p><strong>Ghi nhớ</strong> Handler được chọn mới là một mốc quan sát. Chỉ các sự kiện xuất hiện trong trace mới xác nhận code tương ứng đã chạy.</p>
    </Panel>
  </>;
}
