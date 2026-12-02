import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Modal } from '../../components/Shared';
import { errorMessage } from '../../lib/api';
import { statusLabel } from '../../types/api';
import { knowledge, knowledgeStatuses, type Entry, type EntryInput } from './api';

export function EntryForm({ entry, importSource, onClose, onSaved }: {
  entry?: Entry;
  importSource?: { id: string; title: string; content: string; category: string; tags: string[]; fileName: string };
  onClose: () => void;
  onSaved: (entry: Entry) => void;
}) {
  const client = useQueryClient();
  const categories = useQuery({ queryKey: ['knowledge-categories'], queryFn: knowledge.categories });
  const [form, setForm] = useState<EntryInput>(entry || (importSource ? {
    title: importSource.title, content: importSource.content, category: importSource.category,
    status: 'DRAFT', tags: importSource.tags, sourceReference: importSource.fileName, reviewDate: null,
  } : {
    title: '', content: '', category: 'General', status: 'DRAFT',
    tags: [], sourceReference: '', reviewDate: null,
  }));
  const [tagText, setTagText] = useState((entry?.tags || importSource?.tags || []).join(', '));
  const [tagError, setTagError] = useState('');
  const save = useMutation({
    mutationFn: (input: EntryInput) => entry ? knowledge.update(entry.id, input)
      : importSource ? knowledge.importDocument(importSource.id, input) : knowledge.create(input),
    onSuccess: data => {
      client.invalidateQueries({ queryKey: ['knowledge'] });
      client.invalidateQueries({ queryKey: ['knowledge-entry', data.id] });
      client.invalidateQueries({ queryKey: ['knowledge-categories'] });
      onSaved(data);
    },
  });

  function submit(event: FormEvent) {
    event.preventDefault();
    const tags = tagText.split(',').map(tag => tag.trim()).filter(Boolean);
    if (tags.length > 20 || tags.some(tag => tag.length > 50)) {
      setTagError('Use up to 20 tags, each no longer than 50 characters.');
      return;
    }
    setTagError('');
    save.mutate({ ...form, tags });
  }

  return <Modal title={entry ? 'Edit knowledge entry' : importSource ? 'Review document knowledge' : 'Add knowledge entry'} onClose={() => { if (!save.isPending) onClose(); }}>
    <p className="dialog-description">{importSource ? 'Review and edit the extracted text before saving. Imported knowledge starts as Draft and stays linked to its source document.' : 'Capture a reusable answer, policy, or piece of company knowledge.'}</p>
    <form className="form" onSubmit={submit}>
      <label>Title<input required maxLength={200} value={form.title}
        onChange={e => setForm({ ...form, title: e.target.value })} placeholder="e.g. Single sign-on support" /></label>
      <label>Content<textarea required rows={8} maxLength={50000} value={form.content}
        onChange={e => setForm({ ...form, content: e.target.value })}
        placeholder="Write the information your team can reuse. Include relevant limitations and scope." /></label>
      <div className="form-row">
        <label>Category
          <input required maxLength={100} value={form.category}
            onChange={e => setForm({ ...form, category: e.target.value })}
            placeholder="e.g. Security" />
          {!!categories.data?.length && <select className="category-picker" aria-label="Use an existing category"
            defaultValue="" onChange={e => {
              if (e.target.value) setForm({ ...form, category: e.target.value });
              e.target.value = '';
            }}>
            <option value="">Use existing category…</option>
            {categories.data.map(category => <option key={category} value={category}>{category}</option>)}
          </select>}
        </label>
        <label>Status<select value={form.status} disabled={!!importSource}
          onChange={e => setForm({ ...form, status: e.target.value as EntryInput['status'] })}>
          {knowledgeStatuses.map(status => <option key={status} value={status}>{statusLabel(status)}</option>)}
        </select></label>
      </div>
      <p className="form-help">Category is free text. Use the picker below the field only when you want to reuse an existing name.</p>
      <label>Tags <span className="optional">(optional, separated by commas)</span>
        <input value={tagText} maxLength={1100} onChange={e => setTagText(e.target.value)} placeholder="security, identity, sso" />
      </label>
      {tagError && <p className="error" role="alert">{tagError}</p>}
      <label>Source reference <span className="optional">(optional)</span>
        <input maxLength={500} value={form.sourceReference || ''} onChange={e => setForm({ ...form, sourceReference: e.target.value })}
          placeholder="e.g. Security policy, section 4.2" />
      </label>
      <label>Review date <span className="optional">(optional)</span>
        <input type="date" value={form.reviewDate || ''} onChange={e => setForm({ ...form, reviewDate: e.target.value || null })} />
      </label>
      <p className="form-help">Status is managed manually in this local workspace. A review date is a reminder; it does not change the status automatically.</p>
      {save.isError && <p className="error" role="alert">{errorMessage(save.error)}</p>}
      <div className="form-actions">
        <button type="button" className="secondary" disabled={save.isPending} onClick={onClose}>Cancel</button>
        <button disabled={save.isPending}>{save.isPending ? 'Saving…' : entry ? 'Save changes' : 'Create entry'}</button>
      </div>
    </form>
  </Modal>;
}
