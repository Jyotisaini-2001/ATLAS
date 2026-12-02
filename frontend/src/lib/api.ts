import axios from 'axios';
import type { Page, Project, ProjectInput, Question, QuestionInput } from '../types/api';

export const api = axios.create({
  baseURL: '/api',
  timeout: 60000,
  withCredentials: true,
});

api.interceptors.response.use(
  response => response,
  error => {
    if (axios.isAxiosError(error) && error.response?.status === 401
      && !error.config?.url?.includes('/auth/login')
      && !error.config?.url?.includes('/auth/register')
      && !error.config?.url?.includes('/auth/me')
      && typeof window !== 'undefined'
      && !window.location.pathname.startsWith('/login')
      && !window.location.pathname.startsWith('/register')) {
      window.location.assign('/login');
    }
    return Promise.reject(error);
  },
);

export function errorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const fields = error.response?.data?.errors;
    if (fields) return Object.entries(fields).map(([key, value]) => `${key}: ${value}`).join(' · ');
    return error.response?.data?.detail || 'Unable to reach ATLAS. Check that the backend and database are running.';
  }
  return 'Something went wrong. Please try again.';
}

export const rfps = {
  list: async (params: Record<string, string | number>) => (await api.get<Page<Project>>('/rfps', { params })).data,
  get: async (id: string) => (await api.get<Project>(`/rfps/${id}`)).data,
  create: async (input: ProjectInput) => (await api.post<Project>('/rfps', input)).data,
  update: async (id: string, input: ProjectInput) => (await api.put<Project>(`/rfps/${id}`, input)).data,
  delete: async (id: string) => { await api.delete(`/rfps/${id}`); },
  questions: async (id: string, page: number) => (await api.get<Page<Question>>(`/rfps/${id}/questions`, { params: { page, size: 20 } })).data,
  addQuestion: async (id: string, input: QuestionInput) => (await api.post<Question>(`/rfps/${id}/questions`, input)).data,
  updateQuestion: async (id: string, input: QuestionInput) => (await api.put<Question>(`/questions/${id}`, input)).data,
  deleteQuestion: async (id: string) => { await api.delete(`/questions/${id}`); },
};
