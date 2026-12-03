import { Task } from '../app/core/api/models';

export function task(id: number, roomNumber: string, overrides: Partial<Task> = {}): Task {
  return {
    id,
    roomId: Number(roomNumber),
    roomNumber,
    type: 'DEPARTURE_CLEAN',
    priority: 'NORMAL',
    status: 'PENDING',
    assignedToId: null,
    assignedToName: null,
    scheduledFor: '2026-12-03',
    notes: null,
    completedAt: null,
    ...overrides,
  };
}
