import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { errorMessage } from '../../lib/api';
import { authApi } from './api';

export function Register() {
  const navigate = useNavigate();
  const client = useQueryClient();
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const me = useQuery({ queryKey: ['auth', 'me'], queryFn: authApi.me, retry: false });
  const register = useMutation({
    mutationFn: () => authApi.register(email.trim(), password, displayName.trim()),
    onSuccess: (user) => {
      client.setQueryData(['auth', 'me'], user);
      navigate('/dashboard', { replace: true });
    },
  });

  if (me.isSuccess) return <Navigate to="/dashboard" replace />;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    register.mutate();
  };

  return <div className="login-page">
    <form className="login-card" onSubmit={submit}>
      <div className="login-brand"><span className="brand-symbol">A</span> ATLAS<span className="brand-dot">.</span></div>
      <h1>Create account</h1>
      <p>Join the shared workspace. New accounts start as members.</p>
      <label>Display name<input required maxLength={100} autoComplete="name" value={displayName} onChange={e => setDisplayName(e.target.value)} /></label>
      <label>Email<input type="email" required autoComplete="username" value={email} onChange={e => setEmail(e.target.value)} /></label>
      <label>Password<input type="password" required minLength={8} autoComplete="new-password" value={password} onChange={e => setPassword(e.target.value)} /></label>
      {register.isError && <p className="error" role="alert">{errorMessage(register.error)}</p>}
      <button disabled={register.isPending}>{register.isPending ? 'Creating account…' : 'Create account'}</button>
      <p className="auth-switch">Already have an account? <Link to="/login">Sign in</Link></p>
    </form>
  </div>;
}
