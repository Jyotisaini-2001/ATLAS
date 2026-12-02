import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { errorMessage } from '../../lib/api';
import { responses, responseStatusLabel } from '../rfps/responseApi';

export function ReviewQueue() {
  const client = useQueryClient();
  const queue = useQuery({ queryKey: ['review-queue'], queryFn: responses.queue, refetchInterval: 30000 });
  const claim = useMutation({
    mutationFn: (item: { projectId: string; questionId: string }) =>
      responses.claim(item.projectId, item.questionId),
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['review-queue'] });
      client.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });

  return <>
    <div className="page-heading"><div><div className="eyebrow">WORKSPACE</div><h1>Review queue</h1>
      <p>Answers waiting for a reviewer. Claim one, then approve or request changes on the project page.</p></div></div>
    {queue.isPending ? <div className="empty" role="status">Loading review queue…</div>
      : queue.isError ? <div className="empty"><p className="error" role="alert">{errorMessage(queue.error)}</p>
        <button className="secondary" onClick={() => queue.refetch()}>Try again</button></div>
      : !queue.data.length ? <div className="empty"><div className="empty-symbol" aria-hidden="true">✓</div>
        <h3>Nothing waiting for review</h3>
        <p>When someone submits a draft answer, it will show up here.</p></div>
      : <section className="panel"><div className="table-scroll"><table>
        <thead><tr><th>PROJECT</th><th>QUESTION</th><th>SUBMITTED BY</th><th>REVIEWER</th><th>STATUS</th><th><span className="sr-only">Actions</span></th></tr></thead>
        <tbody>{queue.data.map(item => <tr key={item.responseId}>
          <td><Link className="project-link" to={`/rfps/${item.projectId}`}>{item.projectTitle}</Link></td>
          <td><div className="project-link">{item.questionText}</div><span className="table-secondary">{item.section}</span></td>
          <td>{item.submittedByName || '—'}</td>
          <td>{item.reviewerName || 'Unclaimed'}</td>
          <td><span className={`badge badge-${item.status.toLowerCase()}`}><i />{responseStatusLabel(item.status)}</span></td>
          <td><div className="question-actions">
            {!item.reviewerName && <button className="secondary" disabled={claim.isPending}
              onClick={() => claim.mutate({ projectId: item.projectId, questionId: item.questionId })}>Claim</button>}
            <Link className="button-link" to={`/rfps/${item.projectId}`}>Open</Link>
          </div></td>
        </tr>)}</tbody>
      </table></div>
      {claim.isError && <p className="error filter-error" role="alert">{errorMessage(claim.error)}</p>}
      </section>}
  </>;
}
