import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Pagination } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { statusLabel } from '../../types/api';
import { knowledge, knowledgeStatuses, reviewIsDue } from './api';
import { EntryForm } from './EntryForm';
import { KnowledgeStatusBadge } from './KnowledgeStatusBadge';

export function KnowledgeLibrary() {
  const navigate = useNavigate();
  const [create, setCreate] = useState(false);
  const [search, setSearch] = useState('');
  const [term, setTerm] = useState('');
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [tag, setTag] = useState('');
  const [sort, setSort] = useState('updatedAt');
  const [page, setPage] = useState(0);
  useEffect(() => {
    const timer = setTimeout(() => { setTerm(search); setPage(0); }, 300);
    return () => clearTimeout(timer);
  }, [search]);
  const entries = useQuery({
    queryKey: ['knowledge', term, status, category, tag, sort, page],
    queryFn: () => knowledge.list({ search: term, ...(status ? { status } : {}),
      category, tag, sort, page, size: 12 }),
  });
  const categories = useQuery({ queryKey: ['knowledge-categories'], queryFn: knowledge.categories });
  useEffect(() => {
    if (entries.data && page > 0 && page >= entries.data.totalPages) setPage(Math.max(0, entries.data.totalPages - 1));
  }, [entries.data, page]);
  const filtered = !!(term || status || category || tag);

  function clearFilters() {
    setSearch(''); setTerm(''); setStatus(''); setCategory(''); setTag(''); setPage(0);
  }

  return <>
    <div className="eyebrow">YOUR COMPANY’S SHARED KNOWLEDGE</div>
    <div className="page-heading">
      <div><h1>Knowledge Library</h1><p>Trusted information, ready for your next response.</p></div>
      <button onClick={() => setCreate(true)}>＋ Add knowledge</button>
    </div>
    <section className="intro-banner">
      <div className="intro-icon" aria-hidden="true">▥</div>
      <div><h2>Build a reliable source of company knowledge.</h2>
        <p>Keep reusable answers organized, with sources and review dates that give them context.</p></div>
    </section>
    <section className="panel" aria-label="Knowledge entries">
      <div className="panel-heading">
        <div><h2>{status === 'ARCHIVED' ? 'Archived knowledge' : 'Knowledge entries'} <span className="count">{entries.data?.totalElements ?? '—'}</span></h2>
          <p>{status === 'ARCHIVED' ? 'Preserved records. Open an entry to edit and restore it.' : 'Archived entries are hidden. Use the status filter to find them.'}</p></div>
      </div>
      <div className="toolbar knowledge-toolbar">
        <label className="search"><span aria-hidden="true">⌕</span>
          <input aria-label="Search knowledge" maxLength={200} placeholder="Search content, titles, categories, or tags…"
            value={search} onChange={e => setSearch(e.target.value)} /></label>
        <select aria-label="Filter knowledge by status" value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}>
          <option value="">All active statuses</option>{knowledgeStatuses.map(s => <option key={s} value={s}>{statusLabel(s)}</option>)}
        </select>
        <select aria-label="Filter knowledge by category" value={category} onChange={e => { setCategory(e.target.value); setPage(0); }}>
          <option value="">All categories</option>{categories.data?.map(c => <option key={c} value={c}>{c}</option>)}
        </select>
        <select aria-label="Sort knowledge" value={sort} onChange={e => { setSort(e.target.value); setPage(0); }}>
          <option value="updatedAt">Recently updated</option><option value="createdAt">Newest first</option>
          <option value="title">Title A–Z</option><option value="reviewDate">Review date</option>
        </select>
      </div>
      {categories.isError && <p role="alert" className="error filter-error">Categories could not load. <button className="secondary" onClick={() => categories.refetch()}>Retry categories</button></p>}
      {filtered && <div className="active-filters">{tag && <span className="tag">Tag: {tag}</span>}<button className="secondary" onClick={clearFilters}>Clear filters</button></div>}
      {entries.isPending ? <div className="empty" role="status">Loading knowledge…</div>
        : entries.isError ? <div className="empty"><p role="alert" className="error">{errorMessage(entries.error)}</p><button className="secondary" onClick={() => entries.refetch()}>Try again</button></div>
        : !entries.data?.content.length ? <div className="empty">
          <div className="empty-symbol" aria-hidden="true">▥</div>
          <h3>{filtered ? 'No matching knowledge' : 'Your team’s knowledge starts here'}</h3>
          <p>{filtered ? 'Try another search, category, or status.' : 'Add a company policy, product fact, or reusable answer to get started.'}</p>
          {!filtered && <button onClick={() => setCreate(true)}>＋ Add your first entry</button>}
        </div>
        : <div className="knowledge-grid">{entries.data.content.map(entry => <article className="knowledge-card" key={entry.id}>
          <div className="knowledge-card-top"><span className="section-label">{entry.category}</span><KnowledgeStatusBadge value={entry.status} /></div>
          <h3><Link to={`/knowledge/${entry.id}`}>{entry.title}</Link></h3>
          <p className="knowledge-excerpt">{entry.content}</p>
          <div className="tags">{entry.tags.map(t => <button className="tag" key={t} onClick={() => { setTag(t); setPage(0); }} aria-label={`Filter tag ${t}`}>{t}</button>)}</div>
          <div className="knowledge-card-footer"><span>Updated {new Date(entry.updatedAt).toLocaleDateString()}</span>
            {reviewIsDue(entry.reviewDate) ? <span className="review-due">Review due</span> : <span>{entry.sourceType === 'DOCUMENT' ? 'Document source' : 'Manual entry'}</span>}</div>
        </article>)}</div>}
      {entries.data && <Pagination page={page} totalPages={entries.data.totalPages} onChange={setPage} />}
    </section>
    {create && <EntryForm onClose={() => setCreate(false)} onSaved={entry => navigate(`/knowledge/${entry.id}`)} />}
  </>;
}
