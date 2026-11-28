import { api } from '../../lib/api';
import type { Page } from '../../types/api';

export const knowledgeStatuses = ['DRAFT', 'APPROVED', 'OUTDATED', 'ARCHIVED'] as const;
export type KnowledgeStatus = typeof knowledgeStatuses[number];

export interface EntryInput {
  title: string;
  content: string;
  category: string;
  status: KnowledgeStatus;
  tags: string[];
  sourceReference: string | null;
  reviewDate: string | null;
}

export interface Entry extends EntryInput {
  id: string;
  sourceType: 'MANUAL' | 'DOCUMENT';
  sourceDocumentId: string | null;
  sourceFileName: string | null;
  createdAt: string;
  updatedAt: string;
}

export const knowledge = {
  list: async (params: Record<string, string | number>) =>
    (await api.get<Page<Entry>>('/knowledge', { params })).data,
  get: async (id: string) => (await api.get<Entry>(`/knowledge/${id}`)).data,
  categories: async () => (await api.get<string[]>('/knowledge/categories')).data,
  create: async (input: EntryInput) => (await api.post<Entry>('/knowledge', input)).data,
  update: async (id: string, input: EntryInput) =>
    (await api.put<Entry>(`/knowledge/${id}`, input)).data,
  archive: async (id: string) => { await api.delete(`/knowledge/${id}`); },
  importDocument: async (id: string, input: EntryInput) =>
    (await api.post<Entry>(`/documents/${id}/knowledge`, input)).data,
};

export function reviewIsDue(date: string | null): boolean {
  if (!date) return false;
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return new Date(`${date}T00:00:00`) <= today;
}
