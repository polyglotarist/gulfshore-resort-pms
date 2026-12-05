import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SILENT } from './http-context';
import { Department, Employee, EmployeeRequest, Page, Shift, ShiftRequest } from './models';

@Injectable({ providedIn: 'root' })
export class StaffService {
  private readonly http = inject(HttpClient);

  /** Everyone, or one department, active and inactive (managers and admins only). */
  all(department?: Department): Observable<Employee[]> {
    const params: Record<string, string | number> = { size: 500, sort: 'lastName' };
    if (department) {
      params['department'] = department;
    }
    return this.http.get<Page<Employee>>('/api/v1/staff/employees', { params }).pipe(map((page) => page.content));
  }

  /** Active employees of a department. */
  activeIn(department: Department): Observable<Employee[]> {
    return this.all(department).pipe(map((people) => people.filter((e) => e.active)));
  }

  /** The API keeps an existing login link when the request has none, so editing never unlinks. */
  create(request: EmployeeRequest): Observable<Employee> {
    return this.http.post<Employee>('/api/v1/staff/employees', request);
  }

  update(id: number, request: EmployeeRequest): Observable<Employee> {
    return this.http.put<Employee>(`/api/v1/staff/employees/${id}`, request);
  }

  /** Employees are never deleted, so their history stays. */
  deactivate(id: number): Observable<Employee> {
    return this.http.patch<Employee>(`/api/v1/staff/employees/${id}/deactivate`, {});
  }

  /** Everyone's shifts that start between the two dates (inclusive). */
  roster(from: string, to: string): Observable<Shift[]> {
    return this.http.get<Shift[]>('/api/v1/staff/shifts', { params: { from, to } });
  }

  /** At most 16 hours, no overlap with the employee's other shifts, active employees only, not in the past. */
  addShift(request: ShiftRequest): Observable<Shift> {
    return this.http.post<Shift>('/api/v1/staff/shifts', request);
  }

  /** The logged-in user's shifts. 404 when their login has no employee record, which the screen explains itself. */
  myShifts(from: string, to: string): Observable<Shift[]> {
    return this.http.get<Shift[]>('/api/v1/staff/me/shifts', { params: { from, to }, context: new HttpContext().set(SILENT, true) });
  }
}
