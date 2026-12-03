import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Department, Employee, Page } from './models';

@Injectable({ providedIn: 'root' })
export class StaffService {
  private readonly http = inject(HttpClient);

  /** Active employees of a department (managers and admins only). */
  activeIn(department: Department): Observable<Employee[]> {
    return this.http
      .get<Page<Employee>>('/api/v1/staff/employees', { params: { department, size: 200, sort: 'lastName' } })
      .pipe(map((page) => page.content.filter((e) => e.active)));
  }
}
