import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { api } from '../lib/api';

export function Layout() {
  const location = useLocation();
  const section = location.pathname.startsWith('/documents') ? 'Documents'
    : location.pathname.startsWith('/knowledge') ? 'Knowledge Library'
    : location.pathname.startsWith('/rfps') ? 'RFP Projects' : 'Dashboard';
  const health = useQuery({ queryKey: ['health'], queryFn: async () => (await api.get('/health')).data,
    refetchInterval: 30000, retry: false });
  return <div className="app-shell">
    <aside className="sidebar">
      <NavLink className="brand" to="/dashboard"><span className="brand-symbol">A</span> ATLAS<span className="brand-dot">.</span></NavLink>
      <div className="workspace"><span className="workspace-icon">LD</span><div>Local Development<small>Development workspace</small></div></div>
      <div className="nav-label">WORKSPACE</div>
      <nav aria-label="Main navigation">
        <NavLink to="/dashboard"><span aria-hidden="true">◫</span> Dashboard <span className="nav-active-dot" /></NavLink>
        <NavLink to="/rfps"><span aria-hidden="true">▤</span> RFP Projects <span className="nav-active-dot" /></NavLink>
        <NavLink to="/knowledge"><span aria-hidden="true">▥</span> Knowledge Library <span className="nav-active-dot" /></NavLink>
        <NavLink to="/documents"><span aria-hidden="true">▧</span> Documents <span className="nav-active-dot" /></NavLink>
      </nav>
      <div className="coming"><p>COMING NEXT</p><span>Review Queue</span><small>Available in upcoming phases</small></div>
      <div className="sidebar-bottom"><span className="avatar">LD</span><div>Local workspace<small>Development environment</small></div></div>
    </aside>
    <div className="main-shell">
      <header className="topbar"><span>Workspace <span className="breadcrumb-slash">/</span> <strong>{section}</strong></span>
        <span className={`connection ${health.isSuccess ? 'connected' : ''}`} role="status"><i />
          {health.isPending ? 'Connecting…' : health.isSuccess ? 'Database connected' : 'Backend unavailable'}</span>
      </header>
      <main><Outlet /></main>
      <footer>ATLAS <span>Enterprise RFP & Knowledge Intelligence</span><span>Local development</span></footer>
    </div>
  </div>;
}
