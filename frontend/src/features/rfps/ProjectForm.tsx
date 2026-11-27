import { useState, type FormEvent } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { errorMessage, rfps } from '../../lib/api';
import { statuses, statusLabel, type Project, type ProjectInput } from '../../types/api';
import { Modal } from '../../components/Shared';

export function ProjectForm({ project, onClose, onSaved }: { project?: Project; onClose: () => void; onSaved: (project: Project) => void }) {
  const client = useQueryClient();
  const [form, setForm] = useState<ProjectInput>(project || { title: '', customerName: '', description: '', deadline: null, status: 'DRAFT' });
  const save = useMutation({ mutationFn: () => project ? rfps.update(project.id, form) : rfps.create(form),
    onSuccess: data => { client.invalidateQueries({ queryKey: ['projects'] }); client.invalidateQueries({ queryKey: ['project', data.id] }); onSaved(data); } });
  const submit = (event: FormEvent) => { event.preventDefault(); save.mutate(); };
  return <Modal title={project ? 'Edit project' : 'Create a new project'} onClose={onClose}>
    <p className="dialog-description">Bring your next RFP into a focused workspace.</p>
    <form onSubmit={submit} className="form">
      <label>Project name<input required maxLength={200} value={form.title} onChange={e => setForm({ ...form, title: e.target.value })} placeholder="e.g. Enterprise security assessment" /></label>
      <label>Customer<input required maxLength={200} value={form.customerName} onChange={e => setForm({ ...form, customerName: e.target.value })} placeholder="Customer or organization name" /></label>
      <div className="form-row"><label>Deadline<input type="date" value={form.deadline || ''} onChange={e => setForm({ ...form, deadline: e.target.value || null })} /></label>
        <label>Status<select value={form.status} onChange={e => setForm({ ...form, status: e.target.value as ProjectInput['status'] })}>{statuses.map(s => <option key={s} value={s}>{statusLabel(s)}</option>)}</select></label></div>
      <label>Description <span className="optional">(optional)</span><textarea rows={4} maxLength={10000} value={form.description || ''} onChange={e => setForm({ ...form, description: e.target.value })} placeholder="Add context, objectives, or submission requirements…" /></label>
      {save.isError && <p role="alert" className="error">{errorMessage(save.error)}</p>}
      <div className="form-actions"><button type="button" className="secondary" onClick={onClose}>Cancel</button><button disabled={save.isPending}>{save.isPending ? 'Saving…' : project ? 'Save changes' : 'Create project'}</button></div>
    </form>
  </Modal>;
}
