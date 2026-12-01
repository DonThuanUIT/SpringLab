import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom';
import { Overview } from './pages/Overview';
import './styles.css';

createRoot(document.getElementById('root')!).render(
  <BrowserRouter>
    <Routes>
      <Route path="/" element={<Overview />} />
      <Route
        path="*"
        element={
          <main className="mx-auto max-w-4xl p-8">
            <h1 className="mb-4 text-2xl font-semibold">Không tìm thấy trang</h1>
            <Link className="text-primary underline" to="/">Về tổng quan</Link>
          </main>
        }
      />
    </Routes>
  </BrowserRouter>,
);
