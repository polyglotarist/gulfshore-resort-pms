import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SILENT } from './http-context';
import { Guest, GuestBookingRequest, MenuItem, Receipt, ReceiptChannel, ReceiptSent, Reservation, RoomServiceOrder, RoomType, StayOption } from './models';

export interface StaySearch {
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
}

/** The guest-facing booking site: public room search, then the signed-in guest's own bookings. */
@Injectable({ providedIn: 'root' })
export class StayService {
  private readonly http = inject(HttpClient);

  /** Room types that fit the party, cheapest first, with rooms left and a price on every rate plan. No login. */
  search(search: StaySearch): Observable<StayOption[]> {
    const { checkIn, checkOut, adults, children } = search;
    return this.http.get<StayOption[]>('/api/v1/public/stays', {
      params: { checkIn, checkOut, adults, children },
      context: new HttpContext().set(SILENT, true),
    });
  }

  roomTypes(): Observable<RoomType[]> {
    return this.http.get<RoomType[]>('/api/v1/public/room-types');
  }

  profile(): Observable<Guest> {
    return this.http.get<Guest>('/api/v1/me/profile', { context: new HttpContext().set(SILENT, true) });
  }

  myTrips(): Observable<Reservation[]> {
    return this.http.get<Reservation[]>('/api/v1/me/reservations');
  }

  /** The card is checked, not charged (402 if declined); the screen shows the reason itself. */
  book(request: GuestBookingRequest): Observable<Reservation> {
    return this.http.post<Reservation>('/api/v1/me/reservations', request, { context: new HttpContext().set(SILENT, true) });
  }

  cancel(id: number): Observable<Reservation> {
    return this.http.patch<Reservation>(`/api/v1/me/reservations/${id}/cancel`, {});
  }

  // ---- in house: room service ----

  /** The stay the guest is checked in to now; 404 when they aren't (the page says so itself). */
  currentStay(): Observable<Reservation> {
    return this.http.get<Reservation>('/api/v1/me/stay', { context: new HttpContext().set(SILENT, true) });
  }

  menu(): Observable<MenuItem[]> {
    return this.http.get<MenuItem[]>('/api/v1/dining/menu');
  }

  /** Room service to the room the guest is checked in to. */
  order(lines: { menuItemId: number; quantity: number }[], notes: string | null): Observable<RoomServiceOrder> {
    return this.http.post<RoomServiceOrder>('/api/v1/me/orders', { lines, notes });
  }

  myOrders(): Observable<RoomServiceOrder[]> {
    return this.http.get<RoomServiceOrder[]>('/api/v1/me/orders');
  }

  receipt(orderId: number): Observable<Receipt> {
    return this.http.get<Receipt>(`/api/v1/me/orders/${orderId}/receipt`);
  }

  /** Emails or texts the receipt; without an address it goes to the one on the guest's profile. The dialog shows errors. */
  sendReceipt(orderId: number, channel: ReceiptChannel, to: string | null): Observable<ReceiptSent> {
    return this.http.post<ReceiptSent>(`/api/v1/me/orders/${orderId}/receipt/send`, { channel, to },
      { context: new HttpContext().set(SILENT, true) });
  }
}
