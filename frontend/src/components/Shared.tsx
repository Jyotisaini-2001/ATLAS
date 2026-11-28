import { useEffect, useRef, type ReactNode } from 'react';
import { statusLabel, type ProjectStatus } from '../types/api';

export function Status({ value }: { value: ProjectStatus }) {
  return <span className={`badge badge-${value.toLowerCase()}`}><i />{statusLabel(value)}</span>;
}
export function Pagination({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  return <div className="pagination"><span>Page {totalPages ? page + 1 : 0} of {totalPages}</span><div>
    <button className="secondary" disabled={page === 0} onClick={() => onChange(page - 1)}>Previous</button>
    <button className="secondary" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>Next</button>
  </div></div>;
}
export function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => { ref.current?.showModal(); }, []);
  return <dialog ref={ref} onCancel={event => { event.preventDefault(); onClose(); }} aria-label={title}>
    <div className="dialog-header"><h2>{title}</h2><button className="icon-button" aria-label="Close dialog" onClick={onClose}>×</button></div>
    {children}
  </dialog>;
}
