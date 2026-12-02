import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { authApi } from './api';

export function RequireAuth() {
  const location = useLocation();
  const me = useQuery({ queryKey: ['auth', 'me'], queryFn: authApi.me, retry: false, staleTime: 60_000 });
  if (me.isPending) return <div className="login-page"><p role="status">Checking session…</p></div>;
  if (me.isError) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return <Outlet />;
}
