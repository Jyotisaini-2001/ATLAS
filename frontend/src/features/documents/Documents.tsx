import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Pagination } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { documents, extractionLabel, fileSize } from './api';
import { DocumentForm } from './DocumentForm';

export function Documents() {
  const navigate = useNavigate();
  const [upload, setUpload] = useState(false);
  const [search, setSearch] = useState('');
  const [term, setTerm] = useState('');
  const [format, setFormat] = useState('');
  const [archived, setArchived] = useState(false);
  const [sort, setSort] = useState('createdAt');
  const [page, setPage] = useState(0);
  useEffect(() => { const timer = setTimeout(() => { setTerm(search); setPage(0); }, 300); return () => clearTimeout(timer); }, [search]);
  const list = useQuery({ queryKey: ['documents', term, format, archived, sort, page],
    queryFn: () => documents.list({ search: term, format, archived, sort, page, size: 12 }) });
  useEffect(() => { if (list.data && page > 0 && page >= list.data.totalPages) setPage(Math.max(0, list.data.totalPages - 1)); }, [list.data, page]);
  return <>
    <div className="eyebrow">YOUR ORGANIZATION’S SOURCE MATERIAL</div>
    <div className="page-heading"><div><h1>Documents</h1><p>A home for the information behind your answers.</p></div><button onClick={() => setUpload(true)}>＋ Upload document</button></div>
    <section className="intro-banner"><div className="intro-icon" aria-hidden="true">▤</div><div><h2>Keep the source close to the knowledge.</h2><p>Upload your files, preview text, and review it before adding it to the library.</p></div></section>
    <section className="panel" aria-label="Document library"><div className="panel-heading"><div><h2>{archived ? 'Archived documents' : 'All documents'} <span className="count">{list.data?.totalElements ?? '—'}</span></h2><p>PDF, DOCX, TXT, and Markdown support text extraction. XLSX files are stored for download.</p></div></div>
      <div className="toolbar knowledge-toolbar"><label className="search"><span aria-hidden="true">⌕</span><input aria-label="Search documents" maxLength={200} placeholder="Search titles, file names, descriptions, or tags…" value={search} onChange={e => setSearch(e.target.value)} /></label>
        <select aria-label="Filter document format" value={format} onChange={e => { setFormat(e.target.value); setPage(0); }}><option value="">All formats</option>{['TXT', 'MD', 'PDF', 'DOCX', 'XLSX'].map(f => <option key={f}>{f}</option>)}</select>
        <select aria-label="Filter archived documents" value={String(archived)} onChange={e => { setArchived(e.target.value === 'true'); setPage(0); }}><option value="false">Active documents</option><option value="true">Archived documents</option></select>
        <select aria-label="Sort documents" value={sort} onChange={e => { setSort(e.target.value); setPage(0); }}><option value="createdAt">Newest first</option><option value="updatedAt">Recently updated</option><option value="title">Title A–Z</option><option value="sizeBytes">Largest first</option></select>
      </div>
      {list.isPending ? <div className="empty" role="status">Loading documents…</div>
        : list.isError ? <div className="empty"><p className="error" role="alert">{errorMessage(list.error)}</p><button className="secondary" onClick={() => list.refetch()}>Try again</button></div>
        : !list.data?.content.length ? <div className="empty"><div className="empty-symbol" aria-hidden="true">▤</div><h3>{term || format || archived ? 'No matching documents' : 'Start with a source document'}</h3><p>Upload a policy, product guide, or reference document to get started.</p><button onClick={() => setUpload(true)}>＋ Upload document</button></div>
        : <div className="table-scroll"><table><thead><tr><th>DOCUMENT</th><th>CATEGORY</th><th>FORMAT / SIZE</th><th>TEXT PREVIEW</th><th>UPLOADED</th></tr></thead><tbody>{list.data.content.map(d => <tr key={d.id}>
          <td><Link className="project-link" to={`/documents/${d.id}`}>{d.title}</Link><span className="table-secondary">{d.fileName}</span></td><td>{d.category}</td><td>{d.format}<span className="table-secondary">{fileSize(d.sizeBytes)}</span></td><td><span className={`badge ${d.textStatus === 'TEXT_READY' ? 'badge-approved' : ''}`}>{d.format === 'XLSX' ? 'Stored only' : extractionLabel(d.textStatus)}</span></td><td>{new Date(d.createdAt).toLocaleDateString()}</td>
        </tr>)}</tbody></table></div>}
      {list.data && <Pagination page={page} totalPages={list.data.totalPages} onChange={setPage} />}
    </section>
    {upload && <DocumentForm onClose={() => setUpload(false)} onSaved={document => navigate(`/documents/${document.id}`)} />}
  </>;
}
