import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Page, Task } from './models';

@Injectable({ providedIn: 'root' })
export class HousekeepingService {
  private readonly http = inject(HttpClient);

  /** All tasks scheduled for a day (yyyy-MM-dd). */
  forDay(date: string): Observable<Task[]> {
    return this.http
      .get<Page<Task>>('/api/v1/housekeeping/tasks', { params: { date, size: 500 } })
      .pipe(map((page) => page.content));
  }

  /** The logged-in housekeeper's open tasks, highest priority first. */
  mine(): Observable<Task[]> {
    return this.http.get<Task[]>('/api/v1/housekeeping/tasks/mine');
  }

  assign(taskId: number, employeeId: number): Observable<Task> {
    return this.http.patch<Task>(`/api/v1/housekeeping/tasks/${taskId}/assign`, { employeeId });
  }

  start(taskId: number): Observable<Task> {
    return this.http.patch<Task>(`/api/v1/housekeeping/tasks/${taskId}/start`, {});
  }

  complete(taskId: number): Observable<Task> {
    return this.http.patch<Task>(`/api/v1/housekeeping/tasks/${taskId}/complete`, {});
  }

  /** Managers only. Puts the room back on sale when it was the task that blocked it. */
  inspect(taskId: number): Observable<Task> {
    return this.http.patch<Task>(`/api/v1/housekeeping/tasks/${taskId}/inspect`, {});
  }

  /** Any staff member. The room goes out of order unless a guest is in it. */
  reportMaintenance(roomId: number, notes: string): Observable<Task> {
    return this.http.post<Task>('/api/v1/housekeeping/maintenance', { roomId, notes });
  }
}
