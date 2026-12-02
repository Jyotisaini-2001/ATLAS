import { useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { errorMessage, rfps } from '../../lib/api';
import type { Question, QuestionInput } from '../../types/api';
import { Modal, Pagination, Status } from '../../components/Shared';
import { ProjectForm } from './ProjectForm';
import { responses, responseStatusLabel, type QuestionResponse } from './responseApi';

function QuestionForm({ projectId, question, onClose }: { projectId: string; question?: Question; onClose: () => void }) {
  const client = useQueryClient();
  const [form, setForm] = useState<QuestionInput>(question || { section: 'General', questionText: '', displayOrder: 0 });
  const save = useMutation({ mutationFn: () => question ? rfps.updateQuestion(question.id, form) : rfps.addQuestion(projectId, form),
    onSuccess: () => { client.invalidateQueries({ queryKey: ['questions', projectId] }); onClose(); } });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return <Modal title={question ? 'Edit question' : 'Add a question'} onClose={onClose}>
    <form className="form" onSubmit={submit}>
      <label>Section<input required maxLength={200} value={form.section} onChange={e => setForm({ ...form, section: e.target.value })} /></label>
      <label>Question<textarea required rows={5} maxLength={10000} value={form.questionText} placeholder="What does the customer need to know?" onChange={e => setForm({ ...form, questionText: e.target.value })} /></label>
      <label>Display order<input type="number" required min={0} max={2147483647} value={form.displayOrder} onChange={e => setForm({ ...form, displayOrder: Number(e.target.value) })} /></label>
      {save.isError && <p className="error" role="alert">{errorMessage(save.error)}</p>}
      <div className="form-actions"><button type="button" className="secondary" onClick={onClose}>Cancel</button><button disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save question'}</button></div>
    </form>
  </Modal>;
}

function AnswerPanel({ projectId, question, response }: { projectId: string; question: Question; response?: QuestionResponse }) {
  const client = useQueryClient();
  const [draft, setDraft] = useState(response?.answerText || '');
  const [changeNote, setChangeNote] = useState('');
  const locked = response?.status === 'IN_REVIEW' || response?.status === 'APPROVED';
  const editable = !response || response.status === 'DRAFT' || response.status === 'CHANGES_REQUESTED' || response.status === 'READY';

  const invalidate = () => {
    client.invalidateQueries({ queryKey: ['responses', projectId] });
    client.invalidateQueries({ queryKey: ['dashboard'] });
    client.invalidateQueries({ queryKey: ['review-queue'] });
  };

  const generate = useMutation({
    mutationFn: () => responses.generate(projectId, question.id),
    onSuccess: (data) => { setDraft(data.answerText); invalidate(); },
  });
  const save = useMutation({
    mutationFn: () => responses.update(projectId, question.id, draft),
    onSuccess: () => invalidate(),
  });
  const submit = useMutation({
    mutationFn: () => responses.submit(projectId, question.id),
    onSuccess: () => invalidate(),
  });
  const claim = useMutation({
    mutationFn: () => responses.claim(projectId, question.id),
    onSuccess: () => invalidate(),
  });
  const approve = useMutation({
    mutationFn: () => responses.approve(projectId, question.id),
    onSuccess: () => invalidate(),
  });
  const requestChanges = useMutation({
    mutationFn: () => responses.requestChanges(projectId, question.id, changeNote.trim()),
    onSuccess: () => { setChangeNote(''); invalidate(); },
  });
  const history = useQuery({
    queryKey: ['response-history', projectId, question.id],
    queryFn: () => responses.history(projectId, question.id),
    enabled: !!response,
  });

  return <div className="answer-panel">
    <div className="answer-toolbar">
      <strong>Answer</strong>
      {response && <span className={`badge badge-${response.status.toLowerCase()}`}><i />{responseStatusLabel(response.status)}</span>}
      {!locked && <button className="secondary" disabled={generate.isPending} onClick={() => generate.mutate()}>
        {generate.isPending ? 'Generating…' : response ? 'Regenerate with Gemini' : 'Generate with Gemini'}
      </button>}
    </div>
    {generate.isError && <p className="error" role="alert">{errorMessage(generate.error)}</p>}
    {response?.status === 'CHANGES_REQUESTED' && response.reviewNote &&
      <p className="review-feedback" role="status"><strong>Reviewer feedback:</strong> {response.reviewNote}</p>}
    {(response || draft) ? <>
      <textarea rows={5} maxLength={50000} value={draft} disabled={!editable}
        onChange={e => setDraft(e.target.value)} placeholder="Generated or manually written answer" />
      <div className="answer-footer">
        {editable && <button disabled={save.isPending || !draft.trim()} onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save draft'}
        </button>}
        {editable && !!response && <button className="secondary" disabled={submit.isPending || !draft.trim()}
          onClick={() => submit.mutate()}>{submit.isPending ? 'Submitting…' : 'Submit for review'}</button>}
        {response?.status === 'IN_REVIEW' && <>
          <button className="secondary" disabled={claim.isPending} onClick={() => claim.mutate()}>
            {claim.isPending ? 'Claiming…' : response.reviewerName ? `Claimed by ${response.reviewerName}` : 'Claim for review'}
          </button>
          <button disabled={approve.isPending} onClick={() => approve.mutate()}>
            {approve.isPending ? 'Approving…' : 'Approve'}
          </button>
        </>}
      </div>
      {response?.status === 'IN_REVIEW' && <div className="changes-box">
        <label>Request changes<textarea rows={3} maxLength={2000} value={changeNote}
          onChange={e => setChangeNote(e.target.value)} placeholder="What should the author fix?" /></label>
        <button className="secondary" disabled={requestChanges.isPending || !changeNote.trim()}
          onClick={() => requestChanges.mutate()}>{requestChanges.isPending ? 'Sending…' : 'Request changes'}</button>
      </div>}
      {(save.isError || submit.isError || claim.isError || approve.isError || requestChanges.isError) &&
        <p className="error" role="alert">{errorMessage(save.error || submit.error || claim.error || approve.error || requestChanges.error)}</p>}
      {!!response?.citations?.length && <div className="answer-citations">
        <span>Cited knowledge</span>
        {response.citations.map(item => <Link key={item.id} to={`/knowledge/${item.id}`}>{item.title}</Link>)}
      </div>}
      {history.data && history.data.length > 0 && <div className="review-history">
        <span>Review history</span>
        <ul>{history.data.map(event => <li key={event.id}>
          <strong>{event.action.replaceAll('_', ' ').toLowerCase()}</strong> by {event.actorName}
          {event.note ? ` — ${event.note}` : ''}
          <time dateTime={event.createdAt}> {new Date(event.createdAt).toLocaleString()}</time>
        </li>)}</ul>
      </div>}
    </> : <p className="muted">Generate a draft from approved knowledge, or wait until relevant entries are approved.</p>}
  </div>;
}

export function ProjectDetail() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const client = useQueryClient();
  const [edit, setEdit] = useState(false);
  const [questionForm, setQuestionForm] = useState<Question | 'new' | null>(null);
  const [page, setPage] = useState(0);
  const [deleteTarget, setDeleteTarget] = useState<Question | 'project' | null>(null);
  const project = useQuery({ queryKey: ['project', id], queryFn: () => rfps.get(id) });
  const questions = useQuery({ queryKey: ['questions', id, page], queryFn: () => rfps.questions(id, page), enabled: project.isSuccess });
  const answerList = useQuery({ queryKey: ['responses', id], queryFn: () => responses.list(id), enabled: project.isSuccess });
  const byQuestion = useMemo(() => {
    const map = new Map<string, QuestionResponse>();
    answerList.data?.forEach(item => map.set(item.questionId, item));
    return map;
  }, [answerList.data]);
  const remove = useMutation({ mutationFn: async () => {
    if (deleteTarget === 'project') await rfps.delete(id);
    else if (deleteTarget) await rfps.deleteQuestion(deleteTarget.id);
  }, onSuccess: () => {
    if (deleteTarget === 'project') { client.invalidateQueries({ queryKey: ['projects'] }); navigate('/rfps'); }
    else {
      if (questions.data?.content.length === 1 && page > 0) setPage(page - 1);
      client.invalidateQueries({ queryKey: ['questions', id] });
      client.invalidateQueries({ queryKey: ['responses', id] });
      client.invalidateQueries({ queryKey: ['review-queue'] });
    }
    setDeleteTarget(null);
  } });
  if (project.isPending) return <p role="status">Loading project…</p>;
  if (project.isError) return <div className="empty"><p className="error" role="alert">{errorMessage(project.error)}</p><Link to="/rfps">Back to projects</Link></div>;
  const p = project.data;
  return <>
    <Link className="back-link" to="/rfps">← All projects</Link>
    <div className="page-heading"><div><div className="eyebrow">{p.customerName}</div><h1>{p.title}</h1><p>Manage questions, draft answers, and send them for review.</p></div><button className="secondary" onClick={() => setEdit(true)}>Edit project</button></div>
    <section className="project-summary panel"><div><span className="meta-label">STATUS</span><Status value={p.status} /></div><div><span className="meta-label">DEADLINE</span>{p.deadline || 'Not set'}</div><div><span className="meta-label">QUESTIONS</span>{questions.data?.totalElements ?? '—'}</div><div><span className="meta-label">CUSTOMER</span>{p.customerName}</div></section>
    {p.description && <p className="project-description">{p.description}</p>}
    <section className="panel"><div className="panel-heading"><div><h2>Questionnaire</h2><p>Generate drafts, submit for review, then approve or request changes.</p></div><button onClick={() => setQuestionForm('new')}>＋ Add question</button></div>
      {questions.isPending ? <div className="empty" role="status">Loading questions…</div> : questions.isError ? <div className="empty"><p className="error" role="alert">{errorMessage(questions.error)}</p><button className="secondary" onClick={() => questions.refetch()}>Try again</button></div> : !questions.data?.content.length ? <div className="empty"><div className="empty-symbol">?</div><h3>A clear question is a good start.</h3><p>Add your first question to build this questionnaire.</p><button onClick={() => setQuestionForm('new')}>＋ Add a question</button></div> : <div className="question-list">{questions.data.content.map(q => <article className="question" key={q.id}><div className="question-order">{q.displayOrder}</div><div className="question-body"><span className="section-label">Section · {q.section}</span><p>{q.questionText}</p><AnswerPanel key={`${q.id}-${byQuestion.get(q.id)?.updatedAt || 'none'}`} projectId={id} question={q} response={byQuestion.get(q.id)} /></div><div className="question-actions"><button className="secondary" onClick={() => setQuestionForm(q)}>Edit</button><button className="text-danger" onClick={() => { remove.reset(); setDeleteTarget(q); }}>Delete</button></div></article>)}</div>}
      {questions.data && <Pagination page={page} totalPages={questions.data.totalPages} onChange={setPage} />}
    </section>
    <div className="danger-zone"><span>Deleting a project also removes all of its questions and answers.</span><button className="text-danger" onClick={() => { remove.reset(); setDeleteTarget('project'); }}>Delete project</button></div>
    {edit && <ProjectForm key={p.updatedAt} project={p} onClose={() => setEdit(false)} onSaved={() => setEdit(false)} />}
    {questionForm && <QuestionForm projectId={id} question={questionForm === 'new' ? undefined : questionForm} onClose={() => setQuestionForm(null)} />}
    {deleteTarget && <Modal title={deleteTarget === 'project' ? 'Delete this project?' : 'Delete this question?'} onClose={() => setDeleteTarget(null)}><p className="dialog-description">{deleteTarget === 'project' ? 'The project and all of its questions and answers will be permanently removed.' : 'This question and its answer will be permanently removed.'}</p>{remove.isError && <p role="alert" className="error">{errorMessage(remove.error)}</p>}<div className="form-actions"><button className="secondary" onClick={() => setDeleteTarget(null)}>Cancel</button><button className="danger" disabled={remove.isPending} onClick={() => remove.mutate()}>{remove.isPending ? 'Deleting…' : 'Delete'}</button></div></Modal>}
  </>;
}
