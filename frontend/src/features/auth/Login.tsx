import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { errorMessage } from '../../lib/api';
import { authApi } from './api';

export function Login() {
  const navigate = useNavigate();
  const client = useQueryClient();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const me = useQuery({ queryKey: ['auth', 'me'], queryFn: authApi.me, retry: false });
  const login = useMutation({
    mutationFn: () => authApi.login(email.trim(), password),
    onSuccess: (user) => {
      client.setQueryData(['auth', 'me'], user);
      navigate('/dashboard', { replace: true });
    },
  });

  if (me.isSuccess) return <Navigate to="/dashboard" replace />;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    login.mutate();
  };

  return <div className="login-page">
    <form className="login-card" onSubmit={submit}>
      <div className="login-brand"><span className="brand-symbol">A</span> ATLAS<span className="brand-dot">.</span></div>
      <h1>Sign in</h1>
      <p>Use your workspace account to continue.</p>
      <label>Email<input type="email" required autoComplete="username" value={email} onChange={e => setEmail(e.target.value)} /></label>
      <label>Password<input type="password" required minLength={8} autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} /></label>
      {login.isError && <p className="error" role="alert">{errorMessage(login.error)}</p>}
      <button disabled={login.isPending}>{login.isPending ? 'Signing in…' : 'Sign in'}</button>
      <p className="auth-switch">New here? <Link to="/register">Create an account</Link></p>
    </form>
  </div>;
}
