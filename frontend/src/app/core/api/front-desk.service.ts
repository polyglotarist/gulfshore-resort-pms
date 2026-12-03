import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CheckInResponse, FrontDeskBoard, Reservation } from './models';

@Injectable({ providedIn: 'root' })
export class FrontDeskService {
  private readonly http = inject(HttpClient);

  /** Arrivals, departures and in-house guests for a day (yyyy-MM-dd); the API's today when omitted. */
  board(date?: string): Observable<FrontDeskBoard> {
    return this.http.get<FrontDeskBoard>('/api/v1/front-desk/board', { params: date ? { date } : {} });
  }

  /** Needs a VACANT_CLEAN room and today within the stay; posts the room charge and issues a key. */
  checkIn(reservationId: number): Observable<CheckInResponse> {
    return this.http.post<CheckInResponse>(`/api/v1/front-desk/check-in/${reservationId}`, {});
  }

  /** Needs the folio paid in full; the room goes to VACANT_DIRTY and a cleaning task is created. */
  checkOut(reservationId: number): Observable<Reservation> {
    return this.http.post<Reservation>(`/api/v1/front-desk/check-out/${reservationId}`, {});
  }

  changeRoom(reservationId: number, roomId: number): Observable<Reservation> {
    return this.http.patch<Reservation>(`/api/v1/front-desk/reservations/${reservationId}/room`, { roomId });
  }
}
