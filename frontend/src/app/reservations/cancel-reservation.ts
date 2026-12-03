import { CurrencyPipe, DatePipe } from '@angular/common';
import { Injectable, inject } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { EMPTY, Observable, filter, switchMap, tap } from 'rxjs';
import { Reservation } from '../core/api/models';
import { ReservationsService } from '../core/api/reservations.service';
import { ConfirmData, ConfirmDialog } from '../shared/confirm-dialog';
import { cancellationFee, freeCancellationUntil } from '../shared/reservation-status';

/** Asks first (saying whether a fee applies), then cancels. Emits the cancelled reservation. */
@Injectable({ providedIn: 'root' })
export class CancelReservation {
  private readonly dialog = inject(MatDialog);
  private readonly api = inject(ReservationsService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly currency = new CurrencyPipe('en-US');
  private readonly date = new DatePipe('en-US');

  run(reservation: Reservation): Observable<Reservation> {
    if (reservation.status !== 'CONFIRMED') {
      return EMPTY;
    }
    const fee = cancellationFee(reservation);
    const feeLine =
      fee > 0
        ? `A cancellation fee of ${this.currency.transform(fee, 'USD')} (one night) will be posted to the folio.`
        : `No fee: free cancellation until ${this.date.transform(freeCancellationUntil(reservation), 'EEE MMM d, h:mm a')}.`;
    const data: ConfirmData = {
      title: `Cancel ${reservation.confirmationCode}?`,
      message: `${reservation.guestName}, room ${reservation.roomNumber}, ${reservation.checkIn} to ${reservation.checkOut}.\n\n${feeLine}`,
      confirm: 'Cancel reservation',
      danger: true,
    };
    return this.dialog
      .open(ConfirmDialog, { data, width: '440px' })
      .afterClosed()
      .pipe(
        filter((confirmed) => confirmed === true),
        switchMap(() => this.api.cancel(reservation.id)),
        tap((cancelled) => {
          const charged = cancelled.cancellationFee ? ` · fee ${this.currency.transform(cancelled.cancellationFee, 'USD')}` : '';
          this.snackBar.open(`${cancelled.confirmationCode} cancelled${charged}`, undefined, { duration: 4000 });
        }),
      );
  }
}
