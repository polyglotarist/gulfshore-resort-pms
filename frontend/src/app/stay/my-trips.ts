import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { filter, switchMap } from 'rxjs';
import { Guest, Reservation } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StayService } from '../core/api/stay.service';
import { ConfirmData, ConfirmDialog } from '../shared/confirm-dialog';
import { isoDate, parseIsoDate } from '../shared/dates';
import { ratePlan } from '../shared/rate-plans';
import { RESERVATION_STATUS, cancellationFee, freeCancellationUntil } from '../shared/reservation-status';
import { photosFor } from '../shared/room-photos';

/** /stay/trips: the signed-in guest's bookings, upcoming first; cancel shows the fee before it happens. */
@Component({
  selector: 'app-my-trips',
  imports: [CurrencyPipe, DatePipe, NgTemplateOutlet, RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './my-trips.html',
  styleUrl: './my-trips.scss',
})
export class MyTrips {
  private readonly api = inject(StayService);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly trips = signal<Reservation[] | null>(null);
  protected readonly profile = signal<Guest | null>(null);
  protected readonly message = signal<string | null>(null);
  private readonly typeNames = signal<Record<string, string>>({});
  private readonly today = isoDate(new Date());

  /** Booked or in house, and not over yet: soonest first. */
  protected readonly upcoming = computed(() =>
    (this.trips() ?? [])
      .filter((r) => (r.status === 'CONFIRMED' || r.status === 'CHECKED_IN') && r.checkOut >= this.today)
      .sort((a, b) => a.checkIn.localeCompare(b.checkIn)),
  );
  protected readonly past = computed(() => (this.trips() ?? []).filter((r) => !this.upcoming().includes(r)));

  constructor() {
    this.api.profile().subscribe({
      next: (guest) => this.profile.set(guest),
      error: (err: HttpErrorResponse) =>
        this.message.set(err.status === 404 ? 'This login has no guest profile, so there are no trips to show.' : problemMessage(err)),
    });
    this.api.roomTypes().subscribe((types) => this.typeNames.set(Object.fromEntries(types.map((t) => [t.code, t.name]))));
    this.api.myTrips().subscribe({ next: (trips) => this.trips.set(trips), error: () => this.trips.set([]) });
  }

  cancel(r: Reservation): void {
    const fee = cancellationFee(r);
    const why = ratePlan(r.ratePlan).refundable ? 'it’s less than 48 hours before arrival' : 'the rate is non-refundable';
    const data: ConfirmData = {
      title: `Cancel your stay from ${this.date(r.checkIn).toDateString()}?`,
      message: fee
        ? `A fee of one night, $${fee.toFixed(2)}, applies because ${why}.`
        : `It’s free: you’re cancelling before ${freeCancellationUntil(r).toLocaleString()}.`,
      confirm: 'Cancel stay',
      danger: true,
    };
    this.dialog
      .open(ConfirmDialog, { data, width: '440px' })
      .afterClosed()
      .pipe(
        filter((ok) => ok === true),
        switchMap(() => this.api.cancel(r.id)),
      )
      .subscribe((cancelled) => {
        this.trips.update((list) => (list ?? []).map((t) => (t.id === cancelled.id ? cancelled : t)));
        this.snackBar.open(`Stay ${cancelled.confirmationCode} cancelled`, undefined, { duration: 4000 });
      });
  }

  date(iso: string): Date {
    return parseIsoDate(iso)!;
  }

  typeName(r: Reservation): string {
    return this.typeNames()[r.roomTypeCode] ?? r.roomTypeCode;
  }

  photo(r: Reservation): string {
    return photosFor(r.roomTypeCode)[0]?.src ?? '';
  }

  plan(r: Reservation): string {
    return ratePlan(r.ratePlan).label;
  }

  status(r: Reservation) {
    return RESERVATION_STATUS[r.status];
  }
}
