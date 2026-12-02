import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { errorMessage } from '../../lib/api';
import { statusLabel } from '../../types/api';
import { Status } from '../../components/Shared';
import { getDashboard, type DashboardData } from './api';

const number = (value: number) => value.toLocaleString();
const date = (value: string) => new Date(`${value}T00:00:00`).toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
const types = { PROJECT: 'RFP project', QUESTION: 'Question', KNOWLEDGE: 'Knowledge entry', DOCUMENT: 'Document' };
function itemLink(item: DashboardData['recentItems'][number]) {
  return item.type === 'QUESTION' ? `/rfps/${item.projectId}` : item.type === 'PROJECT' ? `/rfps/${item.id}`
    : item.type === 'KNOWLEDGE' ? `/knowledge/${item.id}` : `/documents/${item.id}`;
}

export function Dashboard() {
  const dashboard = useQuery({ queryKey: ['dashboard'], queryFn: getDashboard, staleTime: 0, refetchInterval: 30000 });
  if (dashboard.isPending) return <div className="dashboard-loading" role="status"><div className="eyebrow">WORKSPACE OVERVIEW</div><h1>Dashboard</h1><p>Loading your workspace overview…</p></div>;
  if (dashboard.isError) return <div className="empty"><h1>Dashboard unavailable</h1><p className="error" role="alert">{errorMessage(dashboard.error)}</p><button onClick={() => dashboard.refetch()}>Try again</button></div>;
  const data = dashboard.data;
  const { projects, library } = data;
  const cards = [
    { label: 'RFP projects', value: projects.total, detail: 'Across all project statuses', href: '/rfps', symbol: '▤' },
    { label: 'Active projects', value: projects.active, detail: 'All projects except Completed', href: '/rfps', symbol: '↗' },
    { label: 'Questions', value: projects.questions, detail: 'Across all RFP projects', href: '/rfps', symbol: '?' },
    { label: 'Documents', value: library.documents, detail: `${number(library.documentsWithText)} with extracted text · excludes archived`, href: '/documents', symbol: '▧' },
    { label: 'Knowledge entries', value: library.knowledgeEntries, detail: 'Excludes archived entries', href: '/knowledge', symbol: '▥' },
    { label: 'Approved knowledge', value: library.approvedKnowledge, detail: 'Manually marked Approved', href: '/knowledge', symbol: '✓' },
  ];
  return <>
    <div className="eyebrow">WORKSPACE OVERVIEW</div>
    <div className="page-heading"><div><h1>Dashboard</h1><p>Your projects, source documents, and shared knowledge at a glance.</p></div>
      <button className="secondary" disabled={dashboard.isFetching} onClick={() => dashboard.refetch()}>{dashboard.isFetching ? 'Refreshing…' : 'Refresh overview'}</button></div>
    <div className="dashboard-freshness">Updated {new Date(data.generatedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
      <span>Deadline and review dates use {data.timeZone}. Updates every 30 seconds.</span></div>

    <section className="dashboard-metrics" aria-label="Workspace metrics">{cards.map(card => <Link className="metric-card" key={card.label} to={card.href}>
      <div className="metric-card-heading"><span>{card.label}</span><span className="metric-symbol" aria-hidden="true">{card.symbol}</span></div>
      <strong>{number(card.value)}</strong><small>{card.detail}</small>
    </Link>)}</section>

    <div className="dashboard-columns">
      <section className="panel"><div className="panel-heading"><div><h2>Project completion</h2><p>Completed projects as a share of all projects.</p></div><Link className="dashboard-view-link" to="/rfps">View projects ↗</Link></div>
        <div className="completion-overview"><div className="completion-ring" style={{ background: `conic-gradient(#39735b ${projects.completionRate}%, #edf2eb 0)` }} role="img" aria-label={`${projects.completionRate}% of projects completed`}><div aria-hidden="true">{projects.completionRate}%</div></div>
          <div><strong>{number(projects.completed)} of {number(projects.total)} completed</strong><p>{projects.total ? `${number(projects.active)} ${projects.active === 1 ? 'project remains' : 'projects remain'} open.` : 'Create your first project to begin tracking progress.'}</p></div></div>
        <div className="status-breakdown">{projects.byStatus.map(item => <div className="status-breakdown-row" key={item.status}>
          <div><Status value={item.status} /><span>{number(item.count)}</span></div>
          <div className="status-track" role="img" aria-label={`${statusLabel(item.status)}: ${item.count} of ${projects.total} projects`}><span className={`status-fill fill-${item.status.toLowerCase()}`} style={{ width: `${projects.total ? item.count / projects.total * 100 : 0}%` }} /></div>
        </div>)}</div>
      </section>

      <section className="panel"><div className="panel-heading"><div><h2>Needs attention</h2><p>A few useful places to focus next.</p></div></div>
        <div className="attention-list">
          <Link to="/rfps"><span className={`attention-count ${projects.overdue ? 'attention-warning' : ''}`}>{number(projects.overdue)}</span><div><strong>Overdue projects</strong><p>Open projects with a deadline before {date(data.asOfDate)}.</p></div><span aria-hidden="true">↗</span></Link>
          <Link to="/rfps"><span className="attention-count">{number(projects.dueSoon)}</span><div><strong>Upcoming deadlines</strong><p>Due today or through {date(data.deadlineWindowEnd)}.</p></div><span aria-hidden="true">↗</span></Link>
          <Link to="/knowledge"><span className={`attention-count ${library.knowledgeReviewDue ? 'attention-warning' : ''}`}>{number(library.knowledgeReviewDue)}</span><div><strong>Knowledge reviews due</strong><p>Active entries with review dates today or earlier.</p></div><span aria-hidden="true">↗</span></Link>
          <Link to="/knowledge"><span className={`attention-count ${library.outdatedKnowledge ? 'attention-warning' : ''}`}>{number(library.outdatedKnowledge)}</span><div><strong>Outdated knowledge</strong><p>Entries manually marked Outdated.</p></div><span aria-hidden="true">↗</span></Link>
        </div>
        <p className="dashboard-footnote">Review reminders and outdated entries can overlap.</p>
      </section>
    </div>

    <div className="dashboard-columns dashboard-lower">
      <section className="panel"><div className="panel-heading"><div><h2>Project deadlines</h2><p>Overdue and due within the next seven days.</p></div></div>
        {!data.deadlines.length ? <div className="dashboard-empty"><span aria-hidden="true">✓</span><h3>No deadlines in this window</h3><p>Add deadlines to your projects to see them here.</p><Link to="/rfps">Manage projects ↗</Link></div>
          : <div className="deadline-list">{data.deadlines.map(project => <Link to={`/rfps/${project.id}`} key={project.id}>
            <div><strong>{project.title}</strong><p>{project.customerName} · {statusLabel(project.status)}</p></div>
            <span className={`deadline-label ${project.deadline < data.asOfDate ? 'deadline-overdue' : ''}`}>{project.deadline < data.asOfDate ? 'Overdue · ' : project.deadline === data.asOfDate ? 'Today · ' : ''}{date(project.deadline)}</span>
          </Link>)}</div>}
        {!!data.deadlines.length && <p className="dashboard-footnote">Showing up to six open projects, earliest deadline first.</p>}
      </section>

      <section className="panel"><div className="panel-heading"><div><h2>Recently updated</h2><p>The latest changes across your workspace.</p></div></div>
        {!data.recentItems.length ? <div className="dashboard-empty"><span aria-hidden="true">◇</span><h3>Your workspace starts here</h3><p>Create a project, add knowledge, or upload a document.</p></div>
          : <div className="recent-list">{data.recentItems.map(item => <Link to={itemLink(item)} key={`${item.type}-${item.id}`}>
            <span className={`recent-type type-${item.type.toLowerCase()}`} aria-hidden="true">{item.type === 'PROJECT' ? '▤' : item.type === 'DOCUMENT' ? '▧' : item.type === 'KNOWLEDGE' ? '▥' : '?'}</span>
            <div><strong>{item.title}</strong><p>{types[item.type]}{item.status ? ` · ${statusLabel(item.status)}` : ''}</p></div>
            <time dateTime={item.updatedAt}>{new Date(item.updatedAt).toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}</time>
          </Link>)}</div>}
        <p className="dashboard-footnote">Shows each record’s latest update, not a complete activity history.</p>
      </section>
    </div>

    <section className="panel response-overview" aria-label="Response workflow metrics"><div><h2>Response tracking</h2><p>{data.responses.message}</p></div>
      <dl>
        <div><dt>Pending responses</dt><dd>{data.responses.available ? data.responses.pendingResponses : 'Not available yet'}</dd></div>
        <div><dt>Completed responses</dt><dd>{data.responses.available ? data.responses.completedResponses : 'Not available yet'}</dd></div>
        <div><dt>Questions awaiting review</dt><dd>{data.responses.questionsAwaitingReview ?? 'Not available yet'}</dd></div>
      </dl>
    </section>
    <div className="dashboard-quick-links"><span>Keep building your workspace</span><Link to="/rfps">Manage RFPs ↗</Link><Link to="/knowledge">Open knowledge library ↗</Link><Link to="/documents">Manage documents ↗</Link></div>
  </>;
}
