import { useContext, useEffect, useState } from 'react';
import { Events, LabHeader, Meta, Notice, Panel, RequestError, Source } from '../components/LabUi';
import { jsonPost, useRequest } from '../services/api';
import { LabSession } from '../services/session';
import independentCode from '../excerpts/IndependentWriteService.txt?raw';
import atomicCode from '../excerpts/AtomicTransferService.txt?raw';

type Snapshot = { accounts: { id: number; label: string; balance: number }[]; total: number };
type Mode = 'INDEPENDENT' | 'ATOMIC';
type Outcome = 'PARTIAL_COMMIT' | 'ROLLED_BACK' | 'COMMITTED';
type Transfer = {
  requestId: string; mode: Mode; failAfterDebit: boolean; amount: number; outcome: Outcome;
  before: Snapshot; after: Snapshot; events: { stage: string; description: string }[];
};

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const delta = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', signDisplay: 'exceptZero' });
const descriptions: Record<Outcome, { tone: 'danger' | 'success'; detail: string }> = {
  PARTIAL_COMMIT: { tone: 'danger', detail: 'Debit đã commit trước khi xảy ra lỗi. Credit chưa được thực hiện.' },
  ROLLED_BACK: { tone: 'success', detail: 'Dữ liệu giữ nguyên sau rollback của transaction chung.' },
  COMMITTED: { tone: 'success', detail: 'Debit và credit đều được ghi nhận.' },
};

export function TransactionDisaster() {
  const session = useContext(LabSession);
  const [mode, setMode] = useState<Mode>('INDEPENDENT');
  const [fault, setFault] = useState(true);
  const { run, pending, reply } = useRequest<Snapshot | Transfer>();
  const root = '/api/v1/labs/transaction';
  useEffect(() => { void run(root + '/accounts'); }, [run]);

  const data = reply?.ok ? reply.data : null;
  const transfer = data && 'outcome' in data ? data : null;
  const snapshot = transfer ? transfer.after : data && 'accounts' in data ? data : null;

  return <>
    <LabHeader title="Transaction Disaster" section="Spring Transactions"
      objective="Quan sát commit độc lập và rollback bằng số dư đọc trực tiếp từ H2."
      scenario="Hệ thống chuyển tiền mẫu gặp lỗi ngay sau debit. Hai cách đặt transaction boundary có thể tạo ra hai trạng thái khác nhau." />
    <div className="lab-grid">
      <Panel title="Điều khiển giao dịch">
        <p className="context-note">Dữ liệu mô phỏng, DB thật. {session.mode === 'seminar' ? 'Số dư thuộc phiên ẩn danh này.' : <>Phạm vi hiện tại <code>LOCAL_DEMO</code>.</>}</p>
        <fieldset disabled={pending}>
          <legend className="field-label">Transaction boundary</legend>
          <div className="choices">
            <label><input type="radio" name="mode" value="INDEPENDENT" checked={mode === 'INDEPENDENT'}
              onChange={() => setMode('INDEPENDENT')} /> Commit độc lập</label>
            <label><input type="radio" name="mode" value="ATOMIC" checked={mode === 'ATOMIC'}
              onChange={() => setMode('ATOMIC')} /> Transaction chung</label>
          </div>
        </fieldset>
        <label className="check-row"><input type="checkbox" checked={fault} disabled={pending}
          onChange={(event) => setFault(event.target.checked)} /> Gây lỗi sau debit</label>
        <div className="actions">
          <button className="button primary" type="button" disabled={pending || !snapshot}
            onClick={() => void run(root + '/run', jsonPost(JSON.stringify({ mode, failAfterDebit: fault })))}>
            Chạy giao dịch
          </button>
          <button className="button" type="button" disabled={pending}
            onClick={() => void run(root + '/reset', { method: 'POST' })}>Đặt lại số dư</button>
          <button className="button" type="button" disabled={pending}
            onClick={() => void run(root + '/accounts')}>Đọc lại số dư</button>
        </div>
      </Panel>
      <Panel title={transfer ? 'Kết quả giao dịch' : 'Số dư xác nhận'}>
        {pending && <Notice>Đang chờ dữ liệu xác nhận từ backend…</Notice>}
        {!pending && !reply && <Notice>Đang tải số dư…</Notice>}
        {reply && !reply.ok && <RequestError reply={reply}>Đọc lại hoặc đặt lại số dư trước khi chạy tiếp.</RequestError>}
        {reply?.ok && !snapshot && <Notice tone="danger">Phản hồi thiếu dữ liệu số dư. Hãy đọc lại.</Notice>}
        {reply?.ok && snapshot && <>
          <Meta reply={reply} />
          {transfer && <Notice tone={descriptions[transfer.outcome].tone}>
            <strong>{transfer.outcome}</strong> · {descriptions[transfer.outcome].detail}
          </Notice>}
          <dl className="balances">{snapshot.accounts.map((account) => {
            const before = transfer?.before.accounts.find((entry) => entry.id === account.id);
            return <div key={account.id}><dt>Tài khoản {account.label}</dt>
              <dd>{before && <span className="muted">Trước {money.format(before.balance)}</span>}
                <strong>{before ? 'Sau ' : ''}{money.format(account.balance)}</strong>
                {before && <span>Thay đổi {delta.format(account.balance - before.balance)}</span>}</dd></div>;
          })}<div><dt>Tổng số dư</dt><dd>
            {transfer && <span className="muted">Trước {money.format(transfer.before.total)}</span>}
            <strong>{transfer ? 'Sau ' : ''}{money.format(snapshot.total)}</strong>
          </dd></div></dl>
          {transfer && <p className="footnote">Số tiền thử nghiệm {money.format(transfer.amount)}.</p>}
        </>}
      </Panel>
    </div>
    {transfer && <Panel title="Sự kiện đã ghi nhận">
      <Events events={transfer.events.map((event) => ({ stage: event.stage, detail: event.description }))} />
    </Panel>}
    <Source excerpts={[
      { fileName: 'IndependentWriteService.java', method: 'debit', code: independentCode },
      { fileName: 'AtomicTransferService.java', method: 'transfer', code: atomicCode },
    ]} />
    <Panel title="Đọc kết quả">
      <p>Ở chế độ độc lập, debit và credit dùng hai transaction <code>REQUIRES_NEW</code>. Nếu debit đã commit, một lỗi xảy ra trước credit không thể hoàn tác commit đó.</p>
      <p><strong>Ghi nhớ</strong> Flush đưa thay đổi xuống DB trong transaction. Commit mới xác nhận ghi nhận thay đổi. Với transaction chung, lỗi thoát qua Spring proxy có thể rollback phần debit đã flush.</p>
    </Panel>
  </>;
}
