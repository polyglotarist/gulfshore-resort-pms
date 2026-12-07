import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatRadioModule } from '@angular/material/radio';
import { catchError, map, of, switchMap } from 'rxjs';
import { RatePlan, Reservation } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StayService } from '../core/api/stay.service';
import { AuthService } from '../core/auth/auth.service';
import { parseIsoDate } from '../shared/dates';
import { ratePlan } from '../shared/rate-plans';
import { cancellationDeadline } from '../shared/reservation-status';
import { TEST_CARDS } from '../shared/test-cards';
import { RoomGallery } from './room-gallery';

/** /stay/checkout: what you're booking, what it costs, the cancellation rule, a card, Confirm. */
@Component({
  selector: 'app-checkout',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatRadioModule, RoomGallery],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss',
})
export class Checkout {
  private readonly api = inject(StayService);
  protected readonly email = inject(AuthService).user()?.email;

  readonly roomTypeId = input<string>();
  readonly ratePlan = input<string>();
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly adults = input<string>();
  readonly children = input<string>();

  protected readonly cards = TEST_CARDS;
  protected card = TEST_CARDS[0].token;
  protected readonly placing = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly booked = signal<Reservation | null>(null);

  private readonly criteria = computed(() => ({
    checkIn: this.checkIn() ?? '',
    checkOut: this.checkOut() ?? '',
    adults: Number(this.adults() ?? 2),
    children: Number(this.children() ?? 0),
  }));

  /** The room and price, re-quoted from the API rather than trusted from the link. */
  protected readonly offer = toSignal(
    toObservable(this.criteria).pipe(
      switchMap((c) =>
        this.api.search(c).pipe(
          map((options) => {
            const option = options.find((o) => o.roomTypeId === Number(this.roomTypeId()));
            const quote = option?.rates.find((r) => r.ratePlan === this.ratePlan());
            return option && quote ? { option, quote } : { missing: 'This room or rate isn’t available for these dates any more.' };
          }),
          catchError((err: HttpErrorResponse) => of({ missing: problemMessage(err) })),
        ),
      ),
    ),
  );

  protected readonly plan = computed(() => ratePlan((this.ratePlan() ?? 'BEST_AVAILABLE') as RatePlan));
  protected readonly freeUntil = computed(() => cancellationDeadline(this.criteria().checkIn));
  protected readonly backToResults = computed(() => ({ ...this.criteria() }));

  date(iso: string): Date {
    return parseIsoDate(iso)!;
  }

  confirm(): void {
    const offer = this.offer();
    if (!offer || 'missing' in offer || this.placing()) return;
    const c = this.criteria();
    this.placing.set(true);
    this.error.set(null);
    this.api
      .book({ roomTypeId: offer.option.roomTypeId, ratePlan: offer.quote.ratePlan, ...c, cardToken: this.card })
      .subscribe({
        next: (reservation) => {
          this.placing.set(false);
          this.booked.set(reservation);
        },
        error: (err: HttpErrorResponse) => {
          this.placing.set(false);
          this.error.set(err.status === 402 ? `${problemMessage(err)}. Nothing was booked; try another card.` : problemMessage(err));
        },
      });
  }
}
