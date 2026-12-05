import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Shift } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StaffService } from '../core/api/staff.service';
import { addDays, isoDate, parseIsoDate } from '../shared/dates';
import { shiftHours, shiftLabel } from '../shared/shifts';

const DAYS_AHEAD = 14;

/** /my-shifts: any staff member's own next two weeks. */
@Component({
  selector: 'app-my-shifts',
  imports: [DatePipe, MatCardModule, MatIconModule, MatProgressSpinnerModule],
  template: `
    <h1 class="page-title">My shifts</h1>
    <p class="page-subtitle">The next two weeks</p>
    @if (message(); as m) {
      <p class="note" role="alert"><mat-icon>info</mat-icon>{{ m }}</p>
    } @else if (!shifts()) {
      <mat-spinner diameter="40" />
    } @else {
      <p class="total">{{ totalHours() }} hours over {{ shifts()!.length }} {{ shifts()!.length === 1 ? 'shift' : 'shifts' }}</p>
      <div class="list">
        @for (s of shifts(); track s.id) {
          <mat-card appearance="outlined" class="shift" [class.night]="s.endsNextDay">
            <span class="date">{{ dateOf(s) | date: 'EEE, MMM d' }}</span>
            <span class="time">{{ label(s) }}</span>
            @if (s.notes) { <span class="muted">{{ s.notes }}</span> }
          </mat-card>
        } @empty {
          <p class="muted">No shifts in the next two weeks.</p>
        }
      </div>
    }
  `,
  styles: `
    .list { display: flex; flex-direction: column; gap: 8px; max-width: 560px; }
    .shift { display: grid; grid-template-columns: 140px 1fr; gap: 4px 16px; padding: 12px 16px; border-left: 4px solid var(--mat-sys-primary); }
    .shift.night { border-left-color: var(--mat-sys-tertiary); }
    .date { font: var(--mat-sys-title-small); }
    .time { font: var(--mat-sys-body-large); }
    .muted { grid-column: 2; color: var(--mat-sys-on-surface-variant); }
    .total { font: var(--mat-sys-title-small); }
    .note { display: flex; align-items: center; gap: 8px; color: var(--mat-sys-on-surface-variant); }
  `,
})
export class MyShifts {
  protected readonly shifts = signal<Shift[] | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly totalHours = computed(() => (this.shifts() ?? []).reduce((sum, s) => sum + shiftHours(s.startTime, s.endTime), 0));
  protected readonly label = shiftLabel;

  constructor() {
    const today = new Date();
    inject(StaffService)
      .myShifts(isoDate(today), isoDate(addDays(today, DAYS_AHEAD)))
      .subscribe({
        next: (shifts) => this.shifts.set(shifts),
        error: (err: HttpErrorResponse) =>
          this.message.set(err.status === 404 ? "Your login isn't linked to an employee record, so there's no roster for you. Ask a manager." : problemMessage(err)),
      });
  }

  dateOf(shift: Shift): Date {
    return parseIsoDate(shift.date)!;
  }
}
