import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Page, Room } from './models';

@Injectable({ providedIn: 'root' })
export class RoomsService {
  private readonly http = inject(HttpClient);

  /** Every room in the hotel (Gulfshore has 120), ordered by number. */
  all(): Observable<Room[]> {
    return this.http
      .get<Page<Room>>('/api/v1/rooms', { params: { size: 500, sort: 'number' } })
      .pipe(map((page) => page.content));
  }
}
