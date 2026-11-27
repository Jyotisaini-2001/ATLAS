import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { errorMessage, rfps } from '../../lib/api';
import { statusLabel, statuses } from '../../types/api';
import { Pagination, Status } from '../../components/Shared';
import { ProjectForm } from './ProjectForm';

export function ProjectList() {
  const navigate = useNavigate();
  const [create, setCreate] = useState(false);
  const [search, setSearch] = useState('');
  const [term, setTerm] = useState('');
  const [status, setStatus] = useState('');
  const [sort, setSort] = useState('createdAt');
  const [page, setPage] = useState(0);
  useEffect(() => { const timer = setTimeout(() => { setTerm(search); setPage(0); }, 300); return () => clearTimeout(timer); }, [search]);
  const projects = useQuery({ queryKey: ['projects', term, status, sort, page],
    queryFn: () => rfps.list({ search: term, ...(status ? { status } : {}), sort, page, size: 10 }) });
  const filtered = !!term || !!status;
  return <>
    <div className="eyebrow">YOUR RESPONSE WORKSPACE</div>
    <div className="page-heading"><div><h1>RFP Projects</h1><p>Every questionnaire. One organized workspace.</p></div><button onClick={() => setCreate(true)}><span aria-hidden="true">＋</span> New project</button></div>
    <section className="intro-banner"><div className="intro-icon" aria-hidden="true">▤</div><div><h2>Great responses start with a clear plan.</h2><p>Organize customer requests, set deadlines, and build your questionnaire.</p></div></section>
    <section className="panel" aria-label="Projects">
      <div className="panel-heading"><div><h2>All projects <span className="count">{projects.data?.totalElements ?? '—'}</span></h2><p>Your RFPs, RFIs, and customer assessments.</p></div></div>
      <div className="toolbar"><label className="search"><span aria-hidden="true">⌕</span><input aria-label="Search projects" maxLength={200} placeholder="Search projects or customers…" value={search} onChange={e => setSearch(e.target.value)} /></label>
        <select aria-label="Filter by status" value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">All statuses</option>{statuses.map(s => <option key={s} value={s}>{statusLabel(s)}</option>)}</select>
        <select aria-label="Sort projects" value={sort} onChange={e => { setSort(e.target.value); setPage(0); }}><option value="createdAt">Newest first</option><option value="updatedAt">Recently updated</option><option value="deadline">Deadline</option><option value="title">Name A–Z</option></select>
      </div>
      {projects.isPending ? <div className="empty" role="status">Loading projects…</div> : projects.isError ? <div className="empty"><p role="alert" className="error">{errorMessage(projects.error)}</p><button className="secondary" onClick={() => projects.refetch()}>Try again</button></div> : !projects.data?.content.length ? <div className="empty"><div className="empty-symbol" aria-hidden="true">▤</div><h3>{filtered ? 'No matching projects' : 'Your first project starts here'}</h3><p>{filtered ? 'Try another search or status filter.' : 'Create a project to organize an RFP and start adding questions.'}</p>{!filtered && <button onClick={() => setCreate(true)}>＋ Create your first project</button>}</div> : <div className="table-scroll"><table><thead><tr><th>PROJECT / CUSTOMER</th><th>STATUS</th><th>DEADLINE</th><th>CREATED</th><th><span className="sr-only">Open</span></th></tr></thead><tbody>{projects.data.content.map(p => <tr key={p.id}><td><Link className="project-link" to={`/rfps/${p.id}`}>{p.title}</Link><span className="table-secondary">{p.customerName}</span></td><td><Status value={p.status} /></td><td>{p.deadline ? new Date(p.deadline + 'T00:00:00').toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' }) : <span className="muted">Not set</span>}</td><td>{new Date(p.createdAt).toLocaleDateString()}</td><td><Link className="open-link" to={`/rfps/${p.id}`} aria-label={`Open ${p.title}`}>↗</Link></td></tr>)}</tbody></table></div>}
      {projects.data && <Pagination page={page} totalPages={projects.data.totalPages} onChange={setPage} />}
    </section>
    <p className="workspace-note"><span aria-hidden="true">◇</span> A foundation for better answers. Knowledge and AI features will follow in later phases.</p>
    {create && <ProjectForm onClose={() => setCreate(false)} onSaved={p => navigate(`/rfps/${p.id}`)} />}
  </>;
}
