import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Modal } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { EntryForm } from '../knowledge/EntryForm';
import { documents, extractionLabel, fileSize } from './api';
import { DocumentForm } from './DocumentForm';

export function DocumentDetail() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const client = useQueryClient();
  const [edit, setEdit] = useState(false);
  const [importing, setImporting] = useState(false);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const detail = useQuery({ queryKey: ['document', id], queryFn: () => documents.get(id) });
  const extraction = useMutation({ mutationFn: () => documents.extract(id), onSuccess: data => {
    client.setQueryData(['document', id], data);
    client.invalidateQueries({ queryKey: ['documents'] });
  } });
  const lifecycle = useMutation({ mutationFn: async (archive: boolean) => {
    if (archive) await documents.archive(id); else await documents.restore(id);
  }, onSuccess: async () => {
    await client.invalidateQueries({ queryKey: ['document', id] });
    client.invalidateQueries({ queryKey: ['documents'] }); setConfirmArchive(false);
  } });
  if (detail.isPending) return <p role="status">Loading document…</p>;
  if (detail.isError) return <div className="empty"><p className="error" role="alert">{errorMessage(detail.error)}</p><button className="secondary" onClick={() => detail.refetch()}>Try again</button> <Link to="/documents">Back to documents</Link></div>;
  const { document: d, extractedText } = detail.data;
  return <>
    <Link className="back-link" to="/documents">← Documents</Link>
    <div className="page-heading"><div><div className="eyebrow">{d.category}</div><h1>{d.title}</h1><p>{d.fileName} · {d.format} · {fileSize(d.sizeBytes)}</p></div><div className="document-actions"><a className="button-link" href={`/api/documents/${id}/download`}>Download original</a><button className="secondary" onClick={() => setEdit(true)}>Edit information</button></div></div>
    {d.archived && <div className="knowledge-notice">This document is archived. Existing knowledge links and the original file are preserved.</div>}
    {lifecycle.isError && !confirmArchive && <p className="error" role="alert">{errorMessage(lifecycle.error)}</p>}
    <div className="knowledge-detail-grid"><section className="panel knowledge-content">
      <div className="panel-heading"><h2>Text preview</h2><span className="badge">{d.format === 'XLSX' ? 'Stored only' : extractionLabel(d.textStatus)}</span></div>
      {extractedText !== null && (d.format === 'PDF' || d.format === 'DOCX') && <p className="form-help document-notice">This preview contains extracted text. Images and original layout are not reproduced; check the original document before reusing the content.</p>}
      {d.extractionMessage && <p role="status" className="knowledge-notice document-notice">{d.extractionMessage}</p>}
      {d.textTruncated && <p className="knowledge-notice document-notice">The preview is limited to the first 50,000 characters. Download the original for the full document. Knowledge import begins with this preview; review its scope before saving.</p>}
      {extractedText !== null ? <div className="knowledge-text document-preview">{extractedText}</div> : <div className="empty"><h3>Original file stored</h3><p>{d.format === 'XLSX' ? 'XLSX text extraction is not available yet. Download the original to view it.' : 'No text preview is available. Extract text from this file or download the original to inspect it. Image-only content cannot be read without OCR.'}</p></div>}
      {!d.archived && d.format !== 'XLSX' && <div className="document-import"><p>Extract text from the stored original. Existing knowledge entries will stay unchanged.</p><button className="secondary" disabled={extraction.isPending} onClick={() => extraction.mutate()}>{extraction.isPending ? 'Extracting…' : extractedText === null ? 'Extract text' : 'Re-extract text'}</button>{extraction.isError && <p role="alert" className="error">{errorMessage(extraction.error)}</p>}</div>}
      {extractedText !== null && !d.archived && <div className="document-import"><p>Review and edit this text before adding it as Draft knowledge.</p><button onClick={() => setImporting(true)}>Add to knowledge library</button></div>}
    </section>
    <aside className="panel knowledge-metadata" aria-label="Document information"><h2>Document information</h2><dl><dt>Status</dt><dd>{d.archived ? 'Archived' : 'Active'}</dd><dt>Category</dt><dd>{d.category}</dd><dt>Description</dt><dd>{d.description || 'No description added'}</dd><dt>Uploaded</dt><dd>{new Date(d.createdAt).toLocaleString()}</dd><dt>Updated</dt><dd>{new Date(d.updatedAt).toLocaleString()}</dd></dl><div className="tags">{d.tags.map(tag => <span className="tag" key={tag}>{tag}</span>)}</div></aside></div>
    <div className="danger-zone"><span>{d.archived ? 'Restore this document to make it active again.' : 'Archiving preserves the file and any knowledge that references it.'}</span>
      {d.archived ? <button className="secondary" disabled={lifecycle.isPending} onClick={() => lifecycle.mutate(false)}>{lifecycle.isPending ? 'Restoring…' : 'Restore document'}</button>
        : <button className="secondary" onClick={() => { lifecycle.reset(); setConfirmArchive(true); }}>Archive document</button>}</div>
    {edit && <DocumentForm key={d.updatedAt} document={d} onClose={() => setEdit(false)} onSaved={() => setEdit(false)} />}
    {importing && extractedText !== null && <EntryForm importSource={{ id, title: d.title, content: extractedText, category: d.category, tags: d.tags, fileName: d.fileName }} onClose={() => setImporting(false)} onSaved={entry => navigate(`/knowledge/${entry.id}`)} />}
    {confirmArchive && <Modal title="Archive this document?" onClose={() => { if (!lifecycle.isPending) setConfirmArchive(false); }}><p className="dialog-description">The file and source links will be kept. You can restore the document from the archived list.</p>{lifecycle.isError && <p className="error" role="alert">{errorMessage(lifecycle.error)}</p>}<div className="form-actions"><button className="secondary" disabled={lifecycle.isPending} onClick={() => setConfirmArchive(false)}>Cancel</button><button disabled={lifecycle.isPending} onClick={() => lifecycle.mutate(true)}>{lifecycle.isPending ? 'Archiving…' : 'Archive document'}</button></div></Modal>}
  </>;
}
