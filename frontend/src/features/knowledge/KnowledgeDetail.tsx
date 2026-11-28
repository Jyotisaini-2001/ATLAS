import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Modal } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { knowledge, reviewIsDue } from './api';
import { EntryForm } from './EntryForm';
import { KnowledgeStatusBadge } from './KnowledgeStatusBadge';

export function KnowledgeDetail() {
  const { id = '' } = useParams();
  const client = useQueryClient();
  const [edit, setEdit] = useState(false);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const entry = useQuery({ queryKey: ['knowledge-entry', id], queryFn: () => knowledge.get(id) });
  const archive = useMutation({ mutationFn: () => knowledge.archive(id), onSuccess: async () => {
    await client.invalidateQueries({ queryKey: ['knowledge-entry', id] });
    client.invalidateQueries({ queryKey: ['knowledge'] });
    setConfirmArchive(false);
  } });
  if (entry.isPending) return <p role="status">Loading knowledge entry…</p>;
  if (entry.isError) return <div className="empty"><p className="error" role="alert">{errorMessage(entry.error)}</p>
    <button className="secondary" onClick={() => entry.refetch()}>Try again</button> <Link to="/knowledge">Back to library</Link></div>;
  const data = entry.data;
  return <>
    <Link className="back-link" to="/knowledge">← Knowledge Library</Link>
    <div className="page-heading"><div><div className="eyebrow">{data.category}</div><h1>{data.title}</h1>
      <p>Created {new Date(data.createdAt).toLocaleDateString()} · Updated {new Date(data.updatedAt).toLocaleString()}</p></div>
      <button className="secondary" onClick={() => setEdit(true)}>Edit entry</button></div>
    {data.status === 'ARCHIVED' && <div className="knowledge-notice" role="status">This entry is archived. Its content is preserved. Edit it and choose Draft, Approved, or Outdated to restore it.</div>}
    {data.status === 'OUTDATED' && <div className="knowledge-notice">This information is marked outdated. Check its source and update it before reuse.</div>}
    <div className="knowledge-detail-grid">
      <section className="panel knowledge-content"><div className="panel-heading"><h2>Knowledge content</h2><KnowledgeStatusBadge value={data.status} /></div>
        <div className="knowledge-text">{data.content}</div>
        {!!data.tags.length && <div className="tags knowledge-detail-tags">{data.tags.map(tag => <span key={tag} className="tag">{tag}</span>)}</div>}
      </section>
      <aside className="panel knowledge-metadata" aria-label="Entry information">
        <h2>Entry information</h2>
        <dl>
          <dt>Category</dt><dd>{data.category}</dd>
          <dt>Source type</dt><dd>{data.sourceType === 'DOCUMENT' ? 'Imported from document' : 'Manually entered'}</dd>
          {data.sourceDocumentId && <><dt>Source document</dt><dd><Link className="source-document-link" to={`/documents/${data.sourceDocumentId}`}>{data.sourceFileName}</Link></dd></>}
          <dt>Source reference</dt><dd>{data.sourceReference || 'No source reference added'}</dd>
          <dt>Review date</dt><dd>{data.reviewDate ? new Date(`${data.reviewDate}T00:00:00`).toLocaleDateString() : 'Not set'}
            {reviewIsDue(data.reviewDate) && <span className="review-due"> · Review due</span>}</dd>
        </dl>
        <p className="form-help">Source references are supplied by the author and have not been verified. Status is managed manually.</p>
      </aside>
    </div>
    {data.status !== 'ARCHIVED' && <div className="danger-zone"><span>Archive entries that should no longer appear in the active library.</span>
      <button className="secondary" onClick={() => { archive.reset(); setConfirmArchive(true); }}>Archive entry</button></div>}
    {edit && <EntryForm key={data.updatedAt} entry={data} onClose={() => setEdit(false)} onSaved={() => setEdit(false)} />}
    {confirmArchive && <Modal title="Archive this entry?" onClose={() => { if (!archive.isPending) setConfirmArchive(false); }}>
      <p className="dialog-description">The entry will be hidden from the active library. Its content will be kept, and you can restore it at any time.</p>
      {archive.isError && <p className="error" role="alert">{errorMessage(archive.error)}</p>}
      <div className="form-actions"><button className="secondary" disabled={archive.isPending} onClick={() => setConfirmArchive(false)}>Cancel</button>
        <button disabled={archive.isPending} onClick={() => archive.mutate()}>{archive.isPending ? 'Archiving…' : 'Archive entry'}</button></div>
    </Modal>}
  </>;
}
