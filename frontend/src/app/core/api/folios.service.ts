import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SILENT } from './http-context';
import { Folio, PaymentRequest, PostChargeRequest, ReceiptChannel, ReceiptSent } from './models';

@Injectable({ providedIn: 'root' })
export class FoliosService {
  private readonly http = inject(HttpClient);

  forReservation(reservationId: number): Observable<Folio> {
    return this.http.get<Folio>(`/api/v1/folios/by-reservation/${reservationId}`);
  }

  /** The API adds tax for taxable outlets. */
  postCharge(folioId: number, request: PostChargeRequest): Observable<Folio> {
    return this.http.post<Folio>(`/api/v1/folios/${folioId}/charges`, request);
  }

  /** At most the balance; a declined card is a 402 with the gateway's reason. */
  pay(folioId: number, request: PaymentRequest): Observable<Folio> {
    return this.http.post<Folio>(`/api/v1/folios/${folioId}/payments`, request);
  }

  /** Emails or texts the bill; without an address it goes to the one on the guest's profile. The dialog shows errors. */
  sendBill(folioId: number, channel: ReceiptChannel, to: string | null): Observable<ReceiptSent> {
    return this.http.post<ReceiptSent>(`/api/v1/folios/${folioId}/send`, { channel, to }, { context: new HttpContext().set(SILENT, true) });
  }
}
