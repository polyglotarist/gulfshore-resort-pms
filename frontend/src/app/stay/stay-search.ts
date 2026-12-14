import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { catchError, of, switchMap, tap } from 'rxjs';
import { StayOption } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StaySearch, StayService } from '../core/api/stay.service';
import { addDays, isoDate, parseIsoDate } from '../shared/dates';
import { ratePlan } from '../shared/rate-plans';
import { RoomGallery } from './room-gallery';

const MAX_NIGHTS = 30;

/** /stay: pick dates and party, see every room type that fits with its pictures and prices. */
@Component({
  selector: 'app-stay-search',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, MatButtonModule, MatCardModule, MatDatepickerModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule, RoomGallery],
  providers: [provideNativeDateAdapter()],
  templateUrl: './stay-search.html',
  styleUrl: './stay-search.scss',
})
export class StaySearchPage {
  private readonly api = inject(StayService);
  private readonly router = inject(Router);

  // query parameters (shareable, survive a refresh)
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly adults = input<string>();
  readonly children = input<string>();

  protected readonly today = isoDate(new Date());
  /** The calendar greys out every day before this one. */
  protected readonly firstNight = parseIsoDate(this.today)!;
  /** What is searched: the URL, or a week from today for three nights. */
  protected readonly criteria = computed<StaySearch>(() => {
    const checkIn = this.checkIn() ?? isoDate(addDays(new Date(), 7));
    return {
      checkIn,
      checkOut: this.checkOut() ?? isoDate(addDays(parseIsoDate(checkIn) ?? new Date(), 3)),
      adults: Number(this.adults() ?? 2),
      children: Number(this.children() ?? 0),
    };
  });

  // the form, refilled whenever the URL changes
  protected readonly form = signal<StaySearch>({ checkIn: '', checkOut: '', adults: 2, children: 0 });
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly nights = computed(() => {
    const { checkIn, checkOut } = this.criteria();
    return Math.round((parseIsoDate(checkOut)!.getTime() - parseIsoDate(checkIn)!.getTime()) / 86_400_000);
  });

  protected readonly options = toSignal(
    toObservable(this.criteria).pipe(
      tap(() => {
        this.loading.set(true);
        this.error.set(null);
      }),
      switchMap((c) =>
        this.api.search(c).pipe(
          catchError((err: HttpErrorResponse) => {
            this.error.set(problemMessage(err));
            return of([] as StayOption[]);
          }),
        ),
      ),
      tap(() => this.loading.set(false)),
    ),
    { initialValue: [] as StayOption[] },
  );

  protected readonly planInfo = ratePlan;

  constructor() {
    effect(() => this.form.set({ ...this.criteria() }));
  }

  /** Nights chosen in the form so far, shown under the dates; null until both are picked. */
  protected readonly formNights = computed(() => {
    const { checkIn, checkOut } = this.form();
    if (!checkIn || !checkOut || checkOut <= checkIn) return null;
    return Math.round((parseIsoDate(checkOut)!.getTime() - parseIsoDate(checkIn)!.getTime()) / 86_400_000);
  });

  // the calendar's dates, the same objects until the form changes (a new Date each render would reset it)
  protected readonly pickedIn = computed(() => this.dateOf(this.form().checkIn));
  protected readonly pickedOut = computed(() => this.dateOf(this.form().checkOut));

  /** From the calendar: a date, or null while the second click is still to come. */
  pick(key: 'checkIn' | 'checkOut', date: Date | null): void {
    const iso = date ? isoDate(date) : '';
    if (key === 'checkIn' && iso === this.form().checkIn) return;
    if (key === 'checkIn') {
      // a new check-in starts a new range: check-out is picked next
      this.form.update((f) => ({ ...f, checkIn: iso, checkOut: '' }));
    } else {
      this.update('checkOut', iso);
    }
  }

  update<K extends keyof StaySearch>(key: K, value: StaySearch[K]): void {
    this.form.update((f) => {
      const next = { ...f, [key]: value };
      // moving check-in onto or past check-out keeps the stay's length
      if (key === 'checkIn' && next.checkOut <= next.checkIn) {
        next.checkOut = isoDate(addDays(parseIsoDate(next.checkIn)!, 1));
      }
      return next;
    });
  }

  /** Said under the form instead of searching; null when the search can go. */
  protected readonly formProblem = computed(() => {
    const f = this.form();
    if (!f.checkIn || !f.checkOut) return 'Choose your dates';
    if (f.checkIn < this.today) return 'Check-in can’t be in the past';
    if (f.checkOut <= f.checkIn) return 'Check-out must be after check-in';
    const n = Math.round((parseIsoDate(f.checkOut)!.getTime() - parseIsoDate(f.checkIn)!.getTime()) / 86_400_000);
    if (n > MAX_NIGHTS) return `For more than ${MAX_NIGHTS} nights, please call the front desk`;
    if (f.adults < 1) return 'At least one adult';
    return null;
  });

  search(): void {
    if (this.formProblem()) return;
    const { checkIn, checkOut, adults, children } = this.form();
    this.router.navigate(['/stay'], { queryParams: { checkIn, checkOut, adults, children } });
  }

  /** The checkout link for one room type on one rate plan. */
  bookParams(option: StayOption, plan: string): Record<string, string | number> {
    const c = this.criteria();
    return { roomTypeId: option.roomTypeId, ratePlan: plan, checkIn: c.checkIn, checkOut: c.checkOut, adults: c.adults, children: c.children };
  }

  dateOf(iso: string): Date | null {
    return iso ? parseIsoDate(iso) : null;
  }
}
