import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Guest, GuestRequest, Page } from './models';

@Injectable({ providedIn: 'root' })
export class GuestsService {
  private readonly http = inject(HttpClient);

  /** Matches first name, last name or email (contains, any case); everyone when the query is blank. */
  search(query: string, page = 0, size = 20): Observable<Page<Guest>> {
    const params: Record<string, string | number> = { page, size, sort: 'lastName' };
    if (query.trim()) {
      params['query'] = query.trim();
    }
    return this.http.get<Page<Guest>>('/api/v1/guests', { params });
  }

  get(id: number): Observable<Guest> {
    return this.http.get<Guest>(`/api/v1/guests/${id}`);
  }

  create(request: GuestRequest): Observable<Guest> {
    return this.http.post<Guest>('/api/v1/guests', request);
  }

  update(id: number, request: GuestRequest): Observable<Guest> {
    return this.http.put<Guest>(`/api/v1/guests/${id}`, request);
  }

  /** GDPR-style erasure: the API blanks personal data but keeps the stay history. */
  anonymise(id: number): Observable<void> {
    return this.http.delete<void>(`/api/v1/guests/${id}`);
  }
}
