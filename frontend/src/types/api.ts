export const statuses = ['DRAFT', 'IN_PROGRESS', 'UNDER_REVIEW', 'APPROVED', 'COMPLETED'] as const;
export type ProjectStatus = typeof statuses[number];
export const statusLabel = (status: string) => status.toLowerCase().replaceAll('_', ' ').replace(/^./, c => c.toUpperCase());
export interface ProjectInput {
  title: string;
  customerName: string;
  description: string;
  deadline: string | null;
  status: ProjectStatus;
}
export interface Project extends ProjectInput { id: string; createdAt: string; updatedAt: string }
export interface QuestionInput { section: string; questionText: string; displayOrder: number }
export interface Question extends QuestionInput { id: string; projectId: string; createdAt: string; updatedAt: string }
export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number }
