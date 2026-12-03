import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { CreateRoomRequest, Page, Room, RoomStatus, RoomType } from './models';

@Injectable({ providedIn: 'root' })
export class RoomsService {
  private readonly http = inject(HttpClient);

  /** Every room in the hotel (Gulfshore has 120), ordered by number. */
  all(): Observable<Room[]> {
    return this.http
      .get<Page<Room>>('/api/v1/rooms', { params: { size: 500, sort: 'number' } })
      .pipe(map((page) => page.content));
  }

  types(): Observable<RoomType[]> {
    return this.http.get<RoomType[]>('/api/v1/room-types');
  }

  create(request: CreateRoomRequest): Observable<Room> {
    return this.http.post<Room>('/api/v1/rooms', request);
  }

  setStatus(id: number, status: RoomStatus): Observable<Room> {
    return this.http.patch<Room>(`/api/v1/rooms/${id}/status`, { status });
  }

  /** Rooms of a type with no booking overlapping [checkIn, checkOut) that are not out of order. */
  available(roomTypeId: number, checkIn: string, checkOut: string): Observable<Room[]> {
    return this.http.get<Room[]>('/api/v1/reservations/availability', {
      params: { roomTypeId, checkIn, checkOut },
    });
  }
}
