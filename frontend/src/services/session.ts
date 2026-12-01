import { createContext } from 'react';

export const LabSession = createContext<{
  mode: 'local' | 'seminar';
  csrfToken: string | null;
  onExpired: () => void;
}>({ mode: 'local', csrfToken: null, onExpired: () => {} });
