import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { Guest, Reservation } from '../core/api/models';
import { GuestsService } from '../core/api/guests.service';
import { ReservationsService } from '../core/api/reservations.service';
import { AuthService } from '../core/auth/auth.service';
import { CancelReservation } from '../reservations/cancel-reservation';
import { ConfirmData, ConfirmDialog } from '../shared/confirm-dialog';
import { RESERVATION_STATUS } from '../shared/reservation-status';

@Component({
  selector: 'app-guest-detail',
  imports: [CurrencyPipe, DatePipe, RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTableModule],
  templateUrl: './guest-detail.html',
  styleUrl: './guests.scss',
})
export class GuestDetail {
  private readonly guests = inject(GuestsService);
  private readonly reservations = inject(ReservationsService);
  private readonly cancelFlow = inject(CancelReservation);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthService);

  /** Route parameter :id. */
  readonly id = input.required<string>();

  protected readonly guest = signal<Guest | null>(null);
  protected readonly stays = signal<Reservation[] | null>(null);
  protected readonly failed = signal(false);
  protected readonly canBook = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST']);
  protected readonly canAnonymise = this.auth.hasAnyRole(['ADMIN', 'MANAGER']);
  protected readonly columns = ['code', 'dates', 'room', 'status', 'total', 'actions'];

  constructor() {
    effect(() => this.load(Number(this.id())));
  }

  private load(id: number): void {
    this.failed.set(false);
    this.guests.get(id).subscribe({ next: (g) => this.guest.set(g), error: () => this.failed.set(true) });
    this.reservations.forGuest(id).subscribe({ next: (r) => this.stays.set(r), error: () => this.stays.set([]) });
  }

  statusOf(reservation: Reservation) {
    return RESERVATION_STATUS[reservation.status];
  }

  cancel(reservation: Reservation): void {
    this.cancelFlow.run(reservation).subscribe((cancelled) =>
      this.stays.update((stays) => stays!.map((s) => (s.id === cancelled.id ? cancelled : s))),
    );
  }

  anonymise(guest: Guest): void {
    const data: ConfirmData = {
      title: `Anonymise ${guest.firstName} ${guest.lastName}?`,
      message: 'Their name, email, phone, date of birth and preferences are erased for good. Stay history and bills are kept, without the personal details.',
      confirm: 'Anonymise',
      danger: true,
    };
    this.dialog
      .open(ConfirmDialog, { data, width: '440px' })
      .afterClosed()
      .pipe(
        filter((ok) => ok === true),
        switchMap(() => this.guests.anonymise(guest.id)),
        switchMap(() => this.guests.get(guest.id)),
      )
      .subscribe((updated) => {
        this.guest.set(updated);
        this.snackBar.open('Guest anonymised', undefined, { duration: 3000 });
      });
  }
}
