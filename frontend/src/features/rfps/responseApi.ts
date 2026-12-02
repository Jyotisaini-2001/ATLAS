import { api } from '../../lib/api';

export type ResponseStatus = 'DRAFT' | 'IN_REVIEW' | 'CHANGES_REQUESTED' | 'APPROVED' | 'READY';

export interface QuestionResponse {
  id: string;
  questionId: string;
  projectId: string;
  projectTitle: string;
  questionText: string;
  section: string;
  answerText: string;
  status: ResponseStatus;
  model: string | null;
  generatedAt: string | null;
  generatedByUserId: string | null;
  submittedAt: string | null;
  submittedByUserId: string | null;
  submittedByName: string | null;
  reviewerUserId: string | null;
  reviewerName: string | null;
  reviewedAt: string | null;
  reviewNote: string | null;
  citedKnowledgeIds: string[];
  citations: { id: string; title: string; category: string }[];
  createdAt: string;
  updatedAt: string;
}

export interface ReviewQueueItem {
  responseId: string;
  projectId: string;
  projectTitle: string;
  questionId: string;
  section: string;
  questionText: string;
  status: ResponseStatus;
  submittedAt: string | null;
  submittedByName: string | null;
  reviewerName: string | null;
}

export interface ReviewEvent {
  id: string;
  action: string;
  actorUserId: string;
  actorName: string;
  note: string | null;
  createdAt: string;
}

export const responseStatusLabel = (status: ResponseStatus) => {
  switch (status) {
    case 'IN_REVIEW': return 'In review';
    case 'CHANGES_REQUESTED': return 'Changes requested';
    case 'APPROVED': return 'Approved';
    case 'READY': return 'Ready (legacy)';
    default: return 'Draft';
  }
};

export const responses = {
  list: async (projectId: string) =>
    (await api.get<QuestionResponse[]>(`/rfps/${projectId}/responses`)).data,
  generate: async (projectId: string, questionId: string) =>
    (await api.post<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/generate`)).data,
  update: async (projectId: string, questionId: string, answerText: string) =>
    (await api.put<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/response`, { answerText })).data,
  submit: async (projectId: string, questionId: string) =>
    (await api.post<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/response/submit`)).data,
  claim: async (projectId: string, questionId: string) =>
    (await api.post<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/response/claim`)).data,
  approve: async (projectId: string, questionId: string, note?: string) =>
    (await api.post<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/response/approve`, { note: note || null })).data,
  requestChanges: async (projectId: string, questionId: string, note: string) =>
    (await api.post<QuestionResponse>(`/rfps/${projectId}/questions/${questionId}/response/request-changes`, { note })).data,
  history: async (projectId: string, questionId: string) =>
    (await api.get<ReviewEvent[]>(`/rfps/${projectId}/questions/${questionId}/response/history`)).data,
  queue: async () => (await api.get<ReviewQueueItem[]>('/reviews/queue')).data,
};
