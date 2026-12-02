import { api } from '../../lib/api';

export interface AuthUser {
  id: string;
  email: string;
  displayName: string;
  role: string;
  organizationId: string;
  organizationName: string;
}

export const authApi = {
  login: async (email: string, password: string) =>
    (await api.post<AuthUser>('/auth/login', { email, password })).data,
  register: async (email: string, password: string, displayName: string) =>
    (await api.post<AuthUser>('/auth/register', { email, password, displayName })).data,
  logout: async () => { await api.post('/auth/logout'); },
  me: async () => (await api.get<AuthUser>('/auth/me')).data,
};
