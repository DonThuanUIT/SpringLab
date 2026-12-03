import { useCallback, useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, NavLink, Route, Routes, useLocation } from 'react-router-dom';
import { JpaRace } from './pages/JpaRace';
import { Overview, labNotes, type Lab } from './pages/Overview';
import { RequestJourney } from './pages/RequestJourney';
import { TransactionDisaster } from './pages/TransactionDisaster';
import { Notice, Panel, RequestError } from './components/LabUi';
import { useRequest, type Problem } from './services/api';
import { LabSession } from './services/session';
import './styles.css';

function App() {
  const [menuOpen, setMenuOpen] = useState(false);
  const location = useLocation();
  const health = useRequest<{ status: string }>();
  const catalog = useRequest<Lab[]>();
  const sessionMode = useRequest<{ mode: 'local' | 'seminar' }>();
  const connection = useRequest<Problem & { csrfToken?: string }>();
  const [mode, setMode] = useState<'local' | 'seminar'>();
  const [token, setToken] = useState<string | null>(null);
  const [expired, setExpired] = useState(false);
  const [code, setCode] = useState('');
  const onExpired = useCallback(() => {
    setToken(null);
    setExpired(true);
  }, []);
  const labSession = useMemo(() => ({ mode: mode ?? 'local', csrfToken: token, onExpired }),
    [mode, token, onExpired]);
  const { run: getHealth } = health;
  const { run: getCatalog } = catalog;
  const { run: getMode } = sessionMode;

  async function connect() {
    const headers = new Headers({ 'X-SpringLab-Session': 'connect' });
    if (code) headers.set('X-SpringLab-Code', code.trim());
    setCode('');
    const response = await connection.run('/api/v1/session', { method: 'POST', headers });
    if (response?.ok && typeof response.data?.csrfToken === 'string') {
      setToken(response.data.csrfToken);
      setExpired(false);
    }
  }

  const refresh = useCallback(() => {
    void getHealth('/actuator/health');
    void getCatalog('/api/v1/labs');
    void getMode('/api/v1/session').then((response) => {
      if (response?.ok && (response.data?.mode === 'local' || response.data?.mode === 'seminar')) {
        setMode(response.data.mode);
      }
    });
  }, [getHealth, getCatalog, getMode]);

  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { window.scrollTo(0, 0); }, [location.pathname]);

  const healthStatus = health.reply?.data?.status;
  const ready = healthStatus === 'UP' && health.reply?.ok;
  const healthLabel = health.pending || !health.reply ? 'Đang kiểm tra…'
    : typeof healthStatus === 'string' ? 'Backend ' + healthStatus : 'Không kết nối được';
  const labs = catalog.reply?.ok && Array.isArray(catalog.reply.data) ? catalog.reply.data : [];
  const experiments = labs.filter((lab) => lab.id in labNotes);
  const upcoming = labs.filter((lab) => lab.priority === 'P1' || lab.priority === 'P2');
  const currentTitle = labs.find((lab) => lab.path === location.pathname)?.title ?? 'SpringLab';

  function closeMenu() { setMenuOpen(false); }

  const needsConnection = mode === 'seminar' && !token;
  const gatedLab = (lab: React.ReactNode) => mode && !needsConnection ? lab :
    <Panel title={currentTitle}>
      {!mode ? <Notice>{sessionMode.pending ? 'Đang kiểm tra chế độ thực hành…'
        : 'Không xác nhận được chế độ thực hành. Kiểm tra lại backend.'}</Notice> :
        <form onSubmit={(event) => { event.preventDefault(); void connect(); }}>
          {expired && <Notice tone="warning">Phiên đã hết hạn. Kết nối lại để nhận số dư mới.</Notice>}
          {connection.reply && !connection.reply.ok && <RequestError reply={connection.reply} />}
          {connection.reply?.data?.type?.endsWith('participation-code') &&
            <label className="field-label">Mã tham gia
              <input type="password" value={code} autoComplete="off" maxLength={128}
                onChange={(event) => setCode(event.target.value)} />
            </label>}
          <button className="button primary" type="submit" disabled={connection.pending}>
            {expired ? 'Kết nối lại' : 'Bắt đầu phiên ẩn danh'}
          </button>
        </form>}
    </Panel>;

  return <div className="shell">
    <a className="skip-link" href="#content">Đến nội dung</a>
    <aside className="sidebar">
      <div className="sidebar-header">
        <Link className="brand" to="/" onClick={closeMenu}>
          <span className="brand-mark" aria-hidden="true">S<span>.</span></span>
          <span><strong>SpringLab</strong><small>Spring Boot Lab</small></span>
        </Link>
        <button type="button" className="button menu-toggle" aria-expanded={menuOpen} aria-controls="lab-nav"
          onClick={() => setMenuOpen((open) => !open)}>{menuOpen ? 'Đóng menu' : 'Menu'}</button>
      </div>
      <nav id="lab-nav" className={menuOpen ? 'nav open' : 'nav'} aria-label="Điều hướng phòng thí nghiệm">
        <NavLink to="/" end onClick={closeMenu}><span aria-hidden="true">⌂</span>Tổng quan</NavLink>
        {experiments.length > 0 && <h2>Thí nghiệm</h2>}
        {experiments.map((lab) => lab.available ?
          <NavLink key={lab.id} to={lab.path} onClick={closeMenu}>
            <span aria-hidden="true">{labNotes[lab.id].icon}</span>{lab.title}
          </NavLink> : <span className="nav-disabled" aria-disabled="true" key={lab.id}>{lab.title}</span>)}
        {upcoming.length > 0 && <h2>Đang chuẩn bị</h2>}
        {upcoming.map((lab) => <span className="nav-disabled" aria-disabled="true" key={lab.id}>
          {lab.title}<small>Coming soon</small>
        </span>)}
      </nav>
      <div className="sidebar-footer"><span aria-hidden="true" />{mode === 'seminar' ? 'Phiên seminar ẩn danh' : mode === 'local' ? 'Phiên thực hành local' : 'Chế độ thực hành chưa xác nhận'}</div>
    </aside>

    <div className="workspace">
      <header className="topbar">
        <span className="breadcrumb">{location.pathname === '/' ? 'Tổng quan' : currentTitle}</span>
        <div className="backend-status">
          <span role="status" className={'health ' + (ready ? 'online' : '')}><span aria-hidden="true" />{healthLabel}</span>
          <button type="button" className="button small" disabled={health.pending || catalog.pending}
            onClick={refresh}>Kiểm tra lại</button>
        </div>
      </header>
      <main className="content" id="content" tabIndex={-1}>
        <LabSession.Provider value={labSession}>
        <Routes>
          <Route path="/" element={<Overview labs={labs} pending={catalog.pending || !catalog.reply}
            catalogFailed={!!catalog.reply && (!catalog.reply.ok || !Array.isArray(catalog.reply.data))} retry={refresh} />} />
          <Route path="/labs/rest" element={gatedLab(<RequestJourney />)} />
          <Route path="/labs/transaction" element={gatedLab(<TransactionDisaster />)} />
          <Route path="/labs/jpa" element={gatedLab(<JpaRace />)} />
          <Route path="*" element={<div className="panel"><h1>Không tìm thấy trang</h1>
            <Link className="button primary" to="/">Về tổng quan</Link></div>} />
        </Routes>
        </LabSession.Provider>
      </main>
    </div>
  </div>;
}

createRoot(document.getElementById('root')!).render(<BrowserRouter><App /></BrowserRouter>);
