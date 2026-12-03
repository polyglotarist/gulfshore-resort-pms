import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { CreateReservationRequest, Page, Reservation } from './models';

@Injectable({ providedIn: 'root' })
export class ReservationsService {
  private readonly http = inject(HttpClient);

  create(request: CreateReservationRequest): Observable<Reservation> {
    return this.http.post<Reservation>('/api/v1/reservations', request);
  }

  get(id: number): Observable<Reservation> {
    return this.http.get<Reservation>(`/api/v1/reservations/${id}`);
  }

  /** A guest's stays, newest check-in first. */
  forGuest(guestId: number): Observable<Reservation[]> {
    return this.http
      .get<Page<Reservation>>('/api/v1/reservations', { params: { guestId, size: 100, sort: 'checkIn,desc' } })
      .pipe(map((page) => page.content));
  }

  cancel(id: number): Observable<Reservation> {
    return this.http.patch<Reservation>(`/api/v1/reservations/${id}/cancel`, {});
  }
}
