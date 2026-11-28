import { api } from '../../lib/api';
import type { ProjectStatus } from '../../types/api';

export interface DashboardData {
  generatedAt: string;
  asOfDate: string;
  timeZone: string;
  deadlineWindowEnd: string;
  projects: {
    total: number; active: number; completed: number; questions: number; completionRate: number;
    overdue: number; dueSoon: number; byStatus: { status: ProjectStatus; count: number }[];
  };
  library: {
    documents: number; documentsWithText: number; archivedDocuments: number; knowledgeEntries: number;
    approvedKnowledge: number; draftKnowledge: number; outdatedKnowledge: number;
    archivedKnowledge: number; knowledgeReviewDue: number;
  };
  responses: { available: boolean; pendingResponses: number | null; completedResponses: number | null;
    questionsAwaitingReview: number | null; message: string };
  deadlines: { id: string; title: string; customerName: string; status: ProjectStatus; deadline: string }[];
  recentItems: { id: string; projectId: string | null; type: 'PROJECT' | 'QUESTION' | 'KNOWLEDGE' | 'DOCUMENT';
    title: string; status: string | null; updatedAt: string }[];
}

export const getDashboard = async () => (await api.get<DashboardData>('/dashboard')).data;
