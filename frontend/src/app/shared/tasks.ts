import { Task, TaskPriority, TaskStatus, TaskType } from '../core/api/models';

export const TASK_TYPES: Record<TaskType, { label: string; icon: string }> = {
  DEPARTURE_CLEAN: { label: 'Departure clean', icon: 'cleaning_services' },
  STAYOVER: { label: 'Stayover', icon: 'bed' },
  TURNDOWN: { label: 'Turndown', icon: 'nightlight' },
  MAINTENANCE: { label: 'Maintenance', icon: 'build' },
};

export const TASK_COLUMNS: { status: TaskStatus; label: string }[] = [
  { status: 'PENDING', label: 'To do' },
  { status: 'IN_PROGRESS', label: 'In progress' },
  { status: 'DONE', label: 'Awaiting inspection' },
  { status: 'INSPECTED', label: 'Inspected' },
];

const RANK: Record<TaskPriority, number> = { HIGH: 0, NORMAL: 1, LOW: 2 };

/** Highest priority first, then by room number. */
export function byPriority(a: Task, b: Task): number {
  return RANK[a.priority] - RANK[b.priority] || a.roomNumber.localeCompare(b.roomNumber, undefined, { numeric: true });
}
