import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SILENT } from './http-context';
import { InHouseGuest, MenuItem, OrderSettlement, OrderStatus, Receipt, ReceiptChannel, ReceiptSent, RoomServiceOrder, TableBooking } from './models';

@Injectable({ providedIn: 'root' })
export class DiningService {
  private readonly http = inject(HttpClient);

  menu(): Observable<MenuItem[]> {
    return this.http.get<MenuItem[]>('/api/v1/dining/menu');
  }

  /** Checked-in stays that room service can be charged to. */
  inHouse(): Observable<InHouseGuest[]> {
    return this.http.get<InHouseGuest[]>('/api/v1/dining/in-house');
  }

  placeOrder(reservationId: number, lines: { menuItemId: number; quantity: number }[], notes: string | null): Observable<RoomServiceOrder> {
    return this.http.post<RoomServiceOrder>('/api/v1/dining/orders', { reservationId, lines, notes });
  }

  /** The kitchen queue: placed and preparing orders, oldest first. */
  openOrders(): Observable<RoomServiceOrder[]> {
    return this.http.get<RoomServiceOrder[]>('/api/v1/dining/orders/open');
  }

  /**
   * Hands an order over: always posted to the folio with tax; CARD or CASH is also paid there and then.
   * A declined card is a 402 and nothing changes; the dialog shows the reason itself.
   */
  deliver(orderId: number, settlement: OrderSettlement, cardToken: string | null): Observable<RoomServiceOrder> {
    return this.http.post<RoomServiceOrder>(`/api/v1/dining/orders/${orderId}/deliver`, { settlement, cardToken },
      { context: new HttpContext().set(SILENT, true) });
  }

  receipt(orderId: number): Observable<Receipt> {
    return this.http.get<Receipt>(`/api/v1/dining/orders/${orderId}/receipt`);
  }

  /** Emails or texts the receipt; without an address it goes to the one on the guest's profile. The dialog shows errors. */
  sendReceipt(orderId: number, channel: ReceiptChannel, to: string | null): Observable<ReceiptSent> {
    return this.http.post<ReceiptSent>(`/api/v1/dining/orders/${orderId}/receipt/send`, { channel, to },
      { context: new HttpContext().set(SILENT, true) });
  }

  /** DELIVERED also posts the order to the guest's folio. */
  setStatus(orderId: number, status: OrderStatus): Observable<RoomServiceOrder> {
    return this.http.patch<RoomServiceOrder>(`/api/v1/dining/orders/${orderId}/status`, { status });
  }

  tables(date: string): Observable<TableBooking[]> {
    return this.http.get<TableBooking[]>('/api/v1/dining/tables', { params: { date } });
  }

  /** reservedAt is local resort time, yyyy-MM-ddTHH:mm:00, on the hour or half hour. */
  bookTable(guestName: string, partySize: number, reservedAt: string, notes: string | null): Observable<TableBooking> {
    return this.http.post<TableBooking>('/api/v1/dining/tables', { guestName, partySize, reservedAt, notes });
  }
}
