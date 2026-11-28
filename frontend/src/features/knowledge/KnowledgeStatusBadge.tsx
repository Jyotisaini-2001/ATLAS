import { statusLabel } from '../../types/api';
import type { KnowledgeStatus } from './api';

export function KnowledgeStatusBadge({ value }: { value: KnowledgeStatus }) {
  return <span className={`badge badge-${value.toLowerCase()}`}><i />{statusLabel(value)}</span>;
}
