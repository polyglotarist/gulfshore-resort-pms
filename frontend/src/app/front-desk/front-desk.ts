import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { BoardEntry, FrontDeskBoard, Reservation } from '../core/api/models';
import { FrontDeskService } from '../core/api/front-desk.service';
import { addDays, isoDate, nights, parseIsoDate } from '../shared/dates';
import { statusInfo } from '../shared/room-status';
import { ChangeRoomDialog } from './change-room-dialog';
import { KeyCardDialog } from './key-card-dialog';

type Tab = 'arrivals' | 'departures' | 'inHouse';

@Component({
  selector: 'app-front-desk',
  imports: [DatePipe, RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressBarModule, MatTabsModule, MatTooltipModule],
  templateUrl: './front-desk.html',
  styleUrl: './front-desk.scss',
})
export class FrontDesk {
  private readonly api = inject(FrontDeskService);
  private readonly dialog = inject(MatDialog);

  protected readonly today = addDays(new Date(), 0);
  protected readonly day = signal(this.today);
  protected readonly board = signal<FrontDeskBoard | null>(null);
  protected readonly loading = signal(false);
  protected readonly failed = signal(false);
  /** Reservation id with a check-in or check-out on its way, to disable its buttons. */
  protected readonly busy = signal<number | null>(null);
  /** The API only checks guests in and out today; other days are for looking ahead or back. */
  protected readonly isToday = computed(() => isoDate(this.day()) === isoDate(this.today));
  protected readonly statusInfo = statusInfo;

  protected readonly tabs: { key: Tab; label: string; empty: string }[] = [
    { key: 'arrivals', label: 'Arrivals', empty: 'No more arrivals.' },
    { key: 'departures', label: 'Departures', empty: 'No departures due.' },
    { key: 'inHouse', label: 'In house', empty: 'Nobody staying on.' },
  ];

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.board(isoDate(this.day())).subscribe({
      next: (board) => {
        this.board.set(board);
        this.failed.set(false);
        this.loading.set(false);
      },
      error: () => {
        this.failed.set(true);
        this.loading.set(false);
      },
    });
  }

  shift(days: number): void {
    this.day.set(addDays(this.day(), days));
    this.load();
  }

  goToday(): void {
    this.day.set(this.today);
    this.load();
  }

  entries(tab: Tab): BoardEntry[] {
    return this.board()?.[tab] ?? [];
  }

  nightsOf(r: Reservation): number {
    return nights(parseIsoDate(r.checkIn)!, parseIsoDate(r.checkOut)!);
  }

  /** Why an arrival can't check in yet, or null if it can. */
  blocker(entry: BoardEntry): string | null {
    if (!this.isToday()) {
      return 'Check-in is only for today';
    }
    return entry.roomStatus === 'VACANT_CLEAN'
      ? null
      : `Room ${entry.reservation.roomNumber} is not ready (${statusInfo(entry.roomStatus).label.toLowerCase()}). Move the guest or wait for housekeeping.`;
  }

  /** A departure is overdue when it was due before the day shown. */
  overdue(r: Reservation): boolean {
    return parseIsoDate(r.checkOut)! < this.day();
  }

  checkIn(entry: BoardEntry): void {
    this.busy.set(entry.reservation.id);
    this.api.checkIn(entry.reservation.id).subscribe({
      next: (result) => {
        this.busy.set(null);
        this.dialog.open(KeyCardDialog, { data: result, width: '380px' });
        this.load();
      },
      error: () => {
        this.busy.set(null);
        this.load();
      },
    });
  }

  changeRoom(entry: BoardEntry): void {
    this.dialog
      .open(ChangeRoomDialog, { data: entry.reservation, width: '480px' })
      .afterClosed()
      .subscribe((moved?: Reservation) => {
        if (moved) {
          this.load();
        }
      });
  }
}
