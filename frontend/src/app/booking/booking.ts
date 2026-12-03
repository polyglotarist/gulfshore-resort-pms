import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatRadioModule } from '@angular/material/radio';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { Subject, catchError, debounceTime, forkJoin, map, of, switchMap } from 'rxjs';
import { Guest, RatePlan, RoomType } from '../core/api/models';
import { GuestsService } from '../core/api/guests.service';
import { ReservationsService } from '../core/api/reservations.service';
import { RoomsService } from '../core/api/rooms.service';
import { TAX_RATE } from '../availability/availability';
import { addDays, isoDate, nights, parseIsoDate } from '../shared/dates';
import { RATE_PLANS, nightlyRate } from '../shared/rate-plans';

/**
 * /book: guest, stay, room type and rate plan on one page. Query parameters (guestId, roomTypeId,
 * checkIn, checkOut, adults) pre-fill it, e.g. from the Availability screen or a guest's profile.
 */
@Component({
  selector: 'app-booking',
  imports: [
    CurrencyPipe,
    DatePipe,
    FormsModule,
    RouterLink,
    MatAutocompleteModule,
    MatButtonModule,
    MatCardModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatRadioModule,
  ],
  providers: [provideNativeDateAdapter()],
  templateUrl: './booking.html',
  styleUrl: './booking.scss',
})
export class Booking {
  private readonly guestsApi = inject(GuestsService);
  private readonly roomsApi = inject(RoomsService);
  private readonly reservationsApi = inject(ReservationsService);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly destroyRef = inject(DestroyRef);

  readonly guestId = input<string>();
  readonly roomTypeId = input<string>();
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly adults = input<string>();

  protected readonly today = addDays(new Date(), 0);
  protected readonly ratePlans = RATE_PLANS;
  protected readonly taxRate = TAX_RATE;

  // guest
  protected readonly guest = signal<Guest | null>(null);
  protected readonly guestQuery = signal('');
  protected readonly guestMatches = signal<Guest[]>([]);
  private readonly guestSearch$ = new Subject<string>();

  // stay
  protected readonly arrive = signal<Date | null>(this.today);
  protected readonly depart = signal<Date | null>(addDays(this.today, 1));
  protected readonly adultCount = signal(2);
  protected readonly childCount = signal(0);

  // room and rate
  protected readonly types = signal<RoomType[]>([]);
  /** Free rooms per type id; null = too small for the party. */
  protected readonly free = signal<Record<number, number | null>>({});
  protected readonly checking = signal(false);
  protected readonly typeId = signal<number | null>(null);
  protected readonly plan = signal<RatePlan>('BEST_AVAILABLE');
  protected readonly saving = signal(false);
  private readonly availability$ = new Subject<void>();

  protected readonly nightCount = computed(() => {
    const [a, b] = [this.arrive(), this.depart()];
    return a && b ? nights(a, b) : 0;
  });
  protected readonly party = computed(() => this.adultCount() + this.childCount());
  protected readonly selectedType = computed(() => this.types().find((t) => t.id === this.typeId()) ?? null);
  protected readonly nightly = computed(() => {
    const type = this.selectedType();
    return type ? nightlyRate(type.baseRate, this.plan()) : 0;
  });
  protected readonly roomTotal = computed(() => this.nightly() * this.nightCount());
  protected readonly canBook = computed(
    () =>
      !!this.guest() &&
      !!this.selectedType() &&
      (this.free()[this.typeId()!] ?? 0) > 0 &&
      this.nightCount() >= 1 &&
      this.adultCount() >= 1 &&
      !this.checking() &&
      !this.saving(),
  );

  constructor() {
    this.guestSearch$
      .pipe(
        debounceTime(250),
        switchMap((q) => (q.trim().length < 2 ? of([]) : this.guestsApi.search(q, 0, 8).pipe(map((p) => p.content), catchError(() => of([]))))),
        takeUntilDestroyed(),
      )
      .subscribe((matches) => this.guestMatches.set(matches.filter((g) => !g.anonymised)));

    this.availability$
      .pipe(
        switchMap(() => this.lookUpAvailability()),
        takeUntilDestroyed(),
      )
      .subscribe((free) => {
        this.free.set(free);
        this.checking.set(false);
        // a type that no longer fits or is sold out can't stay selected
        const id = this.typeId();
        if (id !== null && !free[id]) {
          this.typeId.set(null);
        }
      });
  }

  /** Runs once the router has set the inputs. */
  ngOnInit(): void {
    const arrive = parseIsoDate(this.checkIn());
    const depart = parseIsoDate(this.checkOut());
    if (arrive && arrive >= this.today) {
      this.arrive.set(arrive);
      this.depart.set(depart && depart > arrive ? depart : addDays(arrive, 1));
    }
    const adults = Number(this.adults());
    if (adults >= 1) {
      this.adultCount.set(adults);
    }
    if (this.roomTypeId()) {
      this.typeId.set(Number(this.roomTypeId()));
    }
    if (this.guestId()) {
      this.guestsApi.get(Number(this.guestId())).subscribe((g) => this.guest.set(g));
    }
    this.roomsApi
      .types()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((types) => {
        this.types.set(types);
        this.availability$.next();
      });
  }

  onGuestQuery(value: string): void {
    this.guestQuery.set(value);
    this.guestSearch$.next(value);
  }

  pickGuest(event: MatAutocompleteSelectedEvent): void {
    this.guest.set(event.option.value as Guest);
    this.guestQuery.set('');
    this.guestMatches.set([]);
  }

  guestLabel(guest: Guest | string | null): string {
    return guest && typeof guest === 'object' ? `${guest.firstName} ${guest.lastName}` : (guest ?? '');
  }

  /** Call after any change to dates or party size. */
  stayChanged(): void {
    this.availability$.next();
  }

  private lookUpAvailability() {
    const [arrive, depart] = [this.arrive(), this.depart()];
    const types = this.types();
    if (!arrive || !depart || nights(arrive, depart) < 1 || types.length === 0) {
      return of({} as Record<number, number | null>);
    }
    this.checking.set(true);
    const party = this.party();
    const perType = types.map((type) =>
      type.maxOccupancy < party
        ? of([type.id, null] as const)
        : this.roomsApi.available(type.id, isoDate(arrive), isoDate(depart)).pipe(
            map((rooms) => [type.id, rooms.length] as const),
            catchError(() => of([type.id, 0] as const)),
          ),
    );
    return forkJoin(perType).pipe(map((pairs) => Object.fromEntries(pairs) as Record<number, number | null>));
  }

  planTotal(plan: RatePlan): number {
    const type = this.selectedType();
    return type ? nightlyRate(type.baseRate, plan) * this.nightCount() : 0;
  }

  book(): void {
    if (!this.canBook()) {
      return;
    }
    this.saving.set(true);
    this.reservationsApi
      .create({
        guestId: this.guest()!.id,
        roomTypeId: this.typeId()!,
        checkIn: isoDate(this.arrive()!),
        checkOut: isoDate(this.depart()!),
        adults: this.adultCount(),
        children: this.childCount(),
        ratePlan: this.plan(),
      })
      .subscribe({
        next: (reservation) => {
          this.snackBar.open(`Booked ${reservation.confirmationCode} · room ${reservation.roomNumber}`, undefined, { duration: 5000 });
          this.router.navigate(['/reservations', reservation.id]);
        },
        error: () => {
          // e.g. the last room was just taken: the API's message is shown; refresh the counts
          this.saving.set(false);
          this.availability$.next();
        },
      });
  }
}
