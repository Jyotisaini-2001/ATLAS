import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../lib/api';
import { authApi } from '../features/auth/api';

export function Layout() {
  const location = useLocation();
  const navigate = useNavigate();
  const client = useQueryClient();
  const section = location.pathname.startsWith('/documents') ? 'Documents'
    : location.pathname.startsWith('/knowledge') ? 'Knowledge Library'
    : location.pathname.startsWith('/reviews') ? 'Review Queue'
    : location.pathname.startsWith('/rfps') ? 'RFP Projects' : 'Dashboard';
  const health = useQuery({ queryKey: ['health'], queryFn: async () => (await api.get('/health')).data,
    refetchInterval: 30000, retry: false });
  const me = useQuery({ queryKey: ['auth', 'me'], queryFn: authApi.me, staleTime: 60_000 });
  const logout = useMutation({
    mutationFn: authApi.logout,
    onSuccess: () => {
      client.clear();
      navigate('/login', { replace: true });
    },
  });
  const initials = (me.data?.displayName || 'AT').split(/\s+/).map(part => part[0]).join('').slice(0, 2).toUpperCase();
  return <div className="app-shell">
    <aside className="sidebar">
      <NavLink className="brand" to="/dashboard"><span className="brand-symbol">A</span> ATLAS<span className="brand-dot">.</span></NavLink>
      <div className="workspace"><span className="workspace-icon">{initials}</span><div>{me.data?.organizationName || 'Workspace'}<small>{me.data?.email || 'Signed in'}</small></div></div>
      <div className="nav-label">WORKSPACE</div>
      <nav aria-label="Main navigation">
        <NavLink to="/dashboard"><span aria-hidden="true">◫</span> Dashboard <span className="nav-active-dot" /></NavLink>
        <NavLink to="/rfps"><span aria-hidden="true">▤</span> RFP Projects <span className="nav-active-dot" /></NavLink>
        <NavLink to="/knowledge"><span aria-hidden="true">▥</span> Knowledge Library <span className="nav-active-dot" /></NavLink>
        <NavLink to="/documents"><span aria-hidden="true">▧</span> Documents <span className="nav-active-dot" /></NavLink>
        <NavLink to="/reviews"><span aria-hidden="true">◎</span> Review Queue <span className="nav-active-dot" /></NavLink>
      </nav>
      <div className="sidebar-bottom">
        <span className="avatar">{initials}</span>
        <div>{me.data?.displayName || 'User'}<small>{me.data?.role || 'MEMBER'}</small></div>
        <button type="button" className="text-danger logout-button" disabled={logout.isPending} onClick={() => logout.mutate()}>
          {logout.isPending ? '…' : 'Sign out'}
        </button>
      </div>
    </aside>
    <div className="main-shell">
      <header className="topbar"><span>Workspace <span className="breadcrumb-slash">/</span> <strong>{section}</strong></span>
        <span className={`connection ${health.isSuccess ? 'connected' : ''}`} role="status"><i />
          {health.isPending ? 'Connecting…' : health.isSuccess ? 'Database connected' : 'Backend unavailable'}</span>
      </header>
      <main><Outlet /></main>
      <footer>ATLAS <span>Enterprise RFP & Knowledge Intelligence</span><span>{me.data?.organizationName || 'Workspace'}</span></footer>
    </div>
  </div>;
}
