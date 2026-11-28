import { useState, type FormEvent } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Modal } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { documents, fileSize, type DocumentMetadata, type StoredDocument } from './api';

export function DocumentForm({ document, onClose, onSaved }: {
  document?: StoredDocument; onClose: () => void; onSaved: (document: StoredDocument) => void;
}) {
  const client = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [form, setForm] = useState<DocumentMetadata>(document || { title: '', category: 'General', description: '', tags: [] });
  const [tagText, setTagText] = useState(document?.tags.join(', ') || '');
  const [validation, setValidation] = useState('');
  const save = useMutation({
    mutationFn: (metadata: DocumentMetadata) => document ? documents.update(document.id, metadata) : documents.upload(file!, metadata),
    onSuccess: saved => {
      client.invalidateQueries({ queryKey: ['documents'] });
      client.invalidateQueries({ queryKey: ['document', saved.id] });
      onSaved(saved);
    },
  });
  function submit(event: FormEvent) {
    event.preventDefault();
    const tags = tagText.split(',').map(tag => tag.trim()).filter(Boolean);
    if (!document && (!file || file.size === 0 || file.size > 10 * 1024 * 1024)) {
      setValidation('Choose a nonempty file up to 10 MiB.'); return;
    }
    if (tags.length > 20 || tags.some(tag => tag.length > 50)) {
      setValidation('Use up to 20 tags of 50 characters each.'); return;
    }
    setValidation(''); save.mutate({ ...form, tags });
  }
  return <Modal title={document ? 'Edit document information' : 'Upload a document'} onClose={() => { if (!save.isPending) onClose(); }}>
    <p className="dialog-description">{document ? 'Update the information used to organize this document.' : 'Store your source material and keep it organized.'}</p>
    <form className="form" onSubmit={submit}>
      {!document && <label>File<input type="file" required accept=".txt,.md,.pdf,.docx,.xlsx" onChange={event => {
        const selected = event.target.files?.[0] || null; setFile(selected);
        if (selected && !form.title) setForm({ ...form, title: selected.name.replace(/\.[^.]+$/, '').slice(0, 200) });
      }} /><span className="form-help">TXT, Markdown, PDF, DOCX, or XLSX · up to 10 MiB{file ? ` · ${fileSize(file.size)}` : ''}</span></label>}
      {!document && <p className="form-help">Text preview and knowledge import support searchable PDF, DOCX, UTF-8 TXT, and Markdown. Scanned images need OCR, which is not available yet. XLSX files are stored for download.</p>}
      <label>Title<input required maxLength={200} value={form.title} onChange={e => setForm({ ...form, title: e.target.value })} /></label>
      <label>Category<input required maxLength={100} value={form.category} onChange={e => setForm({ ...form, category: e.target.value })} /></label>
      <label>Description <span className="optional">(optional)</span><textarea rows={3} maxLength={2000} value={form.description || ''} onChange={e => setForm({ ...form, description: e.target.value })} /></label>
      <label>Tags <span className="optional">(optional, separated by commas)</span><input maxLength={1100} value={tagText} onChange={e => setTagText(e.target.value)} placeholder="security, product, compliance" /></label>
      {validation && <p role="alert" className="error">{validation}</p>}
      {save.isError && <p role="alert" className="error">{errorMessage(save.error)}</p>}
      <div className="form-actions"><button type="button" className="secondary" disabled={save.isPending} onClick={onClose}>Cancel</button>
        <button disabled={save.isPending}>{save.isPending ? 'Saving…' : document ? 'Save changes' : 'Upload document'}</button></div>
    </form>
  </Modal>;
}
