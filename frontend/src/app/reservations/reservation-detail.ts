import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Reservation } from '../core/api/models';
import { ReservationsService } from '../core/api/reservations.service';
import { AuthService } from '../core/auth/auth.service';
import { nights, parseIsoDate } from '../shared/dates';
import { ratePlan } from '../shared/rate-plans';
import { RESERVATION_STATUS, cancellationFee, freeCancellationUntil } from '../shared/reservation-status';
import { CancelReservation } from './cancel-reservation';

@Component({
  selector: 'app-reservation-detail',
  imports: [CurrencyPipe, DatePipe, RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './reservation-detail.html',
  styleUrl: './reservation-detail.scss',
})
export class ReservationDetail {
  private readonly api = inject(ReservationsService);
  private readonly cancelFlow = inject(CancelReservation);

  readonly id = input.required<string>();

  protected readonly reservation = signal<Reservation | null>(null);
  protected readonly failed = signal(false);
  protected readonly canCancel = inject(AuthService).hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST']);
  protected readonly status = RESERVATION_STATUS;
  protected readonly ratePlan = ratePlan;

  protected readonly nightCount = computed(() => {
    const r = this.reservation();
    return r ? nights(parseIsoDate(r.checkIn)!, parseIsoDate(r.checkOut)!) : 0;
  });
  protected readonly freeUntil = computed(() => {
    const r = this.reservation();
    return r ? freeCancellationUntil(r) : null;
  });
  protected readonly feeNow = computed(() => {
    const r = this.reservation();
    return r ? cancellationFee(r) : 0;
  });

  constructor() {
    effect(() =>
      this.api.get(Number(this.id())).subscribe({
        next: (r) => this.reservation.set(r),
        error: () => this.failed.set(true),
      }),
    );
  }

  cancel(): void {
    this.cancelFlow.run(this.reservation()!).subscribe((cancelled) => this.reservation.set(cancelled));
  }
}
