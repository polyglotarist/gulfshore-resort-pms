import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { FrontDeskService } from '../core/api/front-desk.service';
import { FrontDeskBoard, Room, RoomStatus } from '../core/api/models';
import { RoomsService } from '../core/api/rooms.service';
import { AuthService } from '../core/auth/auth.service';
import { rolesFor } from '../core/nav';
import { STATUSES, statusInfo } from '../shared/room-status';

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, DecimalPipe, RouterLink, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTooltipModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly rooms = signal<Room[] | null>(null);
  private readonly auth = inject(AuthService);
  private readonly user = this.auth.user;
  /** Front-office roles also see today's arrivals and departures (the board is theirs only). */
  protected readonly frontDesk = signal<FrontDeskBoard | null>(null);

  protected readonly today = new Date();
  protected readonly firstName = computed(() => {
    const email = this.user()?.email ?? '';
    const name = email.split('@')[0].split(/[._]/)[0];
    return name.charAt(0).toUpperCase() + name.slice(1);
  });
  protected readonly loading = computed(() => this.rooms() === null && !this.failed());
  protected readonly failed = signal(false);
  protected readonly statuses = STATUSES;

  protected readonly total = computed(() => this.rooms()?.length ?? 0);
  protected readonly counts = computed(() => {
    const counts: Record<RoomStatus, number> = { VACANT_CLEAN: 0, OCCUPIED: 0, VACANT_DIRTY: 0, OUT_OF_ORDER: 0 };
    for (const room of this.rooms() ?? []) {
      counts[room.status]++;
    }
    return counts;
  });
  /** Occupancy counts only rooms that can be sold: out-of-order rooms are left out. */
  protected readonly occupancy = computed(() => {
    const sellable = this.total() - this.counts().OUT_OF_ORDER;
    return sellable === 0 ? 0 : (100 * this.counts().OCCUPIED) / sellable;
  });
  protected readonly floors = computed(() => {
    const byFloor = new Map<number, Room[]>();
    for (const room of this.rooms() ?? []) {
      byFloor.set(room.floor, [...(byFloor.get(room.floor) ?? []), room]);
    }
    return [...byFloor.entries()].sort(([a], [b]) => b - a).map(([floor, rooms]) => ({ floor, rooms }));
  });

  constructor() {
    if (this.auth.hasAnyRole(rolesFor('/front-desk'))) {
      inject(FrontDeskService).board().subscribe((board) => this.frontDesk.set(board));
    }
    inject(RoomsService).all().subscribe({
      next: (rooms) => this.rooms.set(rooms),
      error: () => this.failed.set(true),
    });
  }

  css(status: RoomStatus): string {
    return statusInfo(status).css;
  }

  label(status: RoomStatus): string {
    return statusInfo(status).label;
  }
}
