import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { forkJoin, map, of } from 'rxjs';
import { Room, RoomType } from '../core/api/models';
import { RoomsService } from '../core/api/rooms.service';
import { AuthService } from '../core/auth/auth.service';
import { addDays, isoDate, nights } from '../shared/dates';

export interface TypeResult {
  type: RoomType;
  /** null when the type sleeps fewer people than asked for (not searched). */
  rooms: Room[] | null;
}

/** Florida sales tax 6% + county 0.5% + tourist development tax 5%, as in the API's billing.tax-rate. */
export const TAX_RATE = 0.115;

@Component({
  selector: 'app-availability',
  imports: [
    CurrencyPipe,
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatCardModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatTooltipModule,
    RouterLink,
  ],
  providers: [provideNativeDateAdapter()],
  templateUrl: './availability.html',
  styleUrl: './availability.scss',
})
export class Availability {
  private readonly api = inject(RoomsService);

  protected readonly today = addDays(new Date(), 0);
  protected readonly checkIn = signal<Date | null>(this.today);
  protected readonly checkOut = signal<Date | null>(addDays(this.today, 1));
  protected readonly guests = signal(2);
  protected readonly taxRate = TAX_RATE;
  protected readonly canBook = inject(AuthService).hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST']);

  protected readonly searching = signal(false);
  protected readonly results = signal<TypeResult[] | null>(null);
  /** The stay the results are for, so editing the form doesn't relabel old results. */
  protected readonly searched = signal<{ checkIn: Date; checkOut: Date; nights: number; guests: number } | null>(null);

  protected readonly nightCount = computed(() => {
    const [a, b] = [this.checkIn(), this.checkOut()];
    return a && b ? nights(a, b) : 0;
  });
  protected readonly canSearch = computed(() => this.nightCount() >= 1 && this.guests() >= 1 && !this.searching());
  protected readonly totalFree = computed(() => (this.results() ?? []).reduce((n, r) => n + (r.rooms?.length ?? 0), 0));

  constructor() {
    this.search();
  }

  search(): void {
    if (!this.canSearch()) {
      return;
    }
    const checkIn = this.checkIn()!;
    const checkOut = this.checkOut()!;
    const guests = this.guests();
    this.searching.set(true);
    this.api.types().subscribe({
      next: (types) => {
        const perType = types.map((type) =>
          type.maxOccupancy < guests
            ? of<TypeResult>({ type, rooms: null })
            : this.api.available(type.id, isoDate(checkIn), isoDate(checkOut)).pipe(map((rooms) => ({ type, rooms }))),
        );
        forkJoin(perType).subscribe({
          next: (results) => {
            this.results.set(results);
            this.searched.set({ checkIn, checkOut, nights: nights(checkIn, checkOut), guests });
            this.searching.set(false);
          },
          error: () => this.searching.set(false),
        });
      },
      error: () => this.searching.set(false),
    });
  }

  /** Room-only total before tax: the API charges the type's base rate for each night. */
  subtotal(type: RoomType): number {
    return type.baseRate * (this.searched()?.nights ?? 0);
  }

  /** Pre-fills the booking screen with this search. */
  bookParams(type: RoomType): Record<string, string | number> {
    const s = this.searched()!;
    return { roomTypeId: type.id, checkIn: isoDate(s.checkIn), checkOut: isoDate(s.checkOut), adults: s.guests };
  }

  roomNumbers(rooms: Room[]): string {
    return rooms.map((r) => r.number).join(', ');
  }
}
