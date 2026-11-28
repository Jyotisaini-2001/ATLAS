import { api } from '../../lib/api';
import type { Page } from '../../types/api';

export interface DocumentMetadata { title: string; category: string; description: string; tags: string[] }
export interface StoredDocument extends DocumentMetadata {
  id: string;
  fileName: string;
  format: string;
  sizeBytes: number;
  archived: boolean;
  textStatus: 'TEXT_READY' | 'STORED' | 'NO_TEXT' | 'ENCRYPTED' | 'FAILED' | 'LIMIT_EXCEEDED';
  extractionMessage: string | null;
  textTruncated: boolean;
  createdAt: string;
  updatedAt: string;
}
export interface DocumentDetail { document: StoredDocument; extractedText: string | null }
export const fileSize = (bytes: number) => bytes < 1024 ? `${bytes} B` : bytes < 1024 * 1024
  ? `${(bytes / 1024).toFixed(1)} KiB` : `${(bytes / 1024 / 1024).toFixed(1)} MiB`;

export const documents = {
  list: async (params: Record<string, string | number | boolean>) =>
    (await api.get<Page<StoredDocument>>('/documents', { params })).data,
  get: async (id: string) => (await api.get<DocumentDetail>(`/documents/${id}`)).data,
  upload: async (file: File, metadata: DocumentMetadata) => {
    const form = new FormData();
    form.append('file', file);
    form.append('metadata', new Blob([JSON.stringify(metadata)], { type: 'application/json' }));
    return (await api.post<StoredDocument>('/documents', form, { timeout: 60000 })).data;
  },
  update: async (id: string, metadata: DocumentMetadata) => (await api.put<StoredDocument>(`/documents/${id}`, metadata)).data,
  archive: async (id: string) => { await api.delete(`/documents/${id}`); },
  restore: async (id: string) => (await api.post<StoredDocument>(`/documents/${id}/restore`)).data,
  extract: async (id: string) => (await api.post<DocumentDetail>(`/documents/${id}/extract`, undefined, { timeout: 60000 })).data,
};

export const extractionLabel = (status: StoredDocument['textStatus']) => ({
  TEXT_READY: 'Available', STORED: 'Not extracted', NO_TEXT: 'No readable text',
  ENCRYPTED: 'Protected', FAILED: 'Extraction failed', LIMIT_EXCEEDED: 'Limit exceeded',
})[status];
