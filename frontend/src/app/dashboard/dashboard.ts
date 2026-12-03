import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Room, RoomStatus } from '../core/api/models';
import { RoomsService } from '../core/api/rooms.service';
import { AuthService } from '../core/auth/auth.service';

interface StatusInfo {
  status: RoomStatus;
  label: string;
  icon: string;
  css: string;
}

export const STATUSES: readonly StatusInfo[] = [
  { status: 'VACANT_CLEAN', label: 'Ready to sell', icon: 'check_circle', css: 'clean' },
  { status: 'OCCUPIED', label: 'Occupied', icon: 'bed', css: 'occupied' },
  { status: 'VACANT_DIRTY', label: 'Needs cleaning', icon: 'cleaning_services', css: 'dirty' },
  { status: 'OUT_OF_ORDER', label: 'Out of order', icon: 'build', css: 'ooo' },
];

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, DecimalPipe, MatCardModule, MatIconModule, MatProgressSpinnerModule, MatTooltipModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly rooms = signal<Room[] | null>(null);
  private readonly user = inject(AuthService).user;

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
    inject(RoomsService).all().subscribe({
      next: (rooms) => this.rooms.set(rooms),
      error: () => this.failed.set(true),
    });
  }

  css(status: RoomStatus): string {
    return STATUSES.find((s) => s.status === status)!.css;
  }

  label(status: RoomStatus): string {
    return STATUSES.find((s) => s.status === status)!.label;
  }
}
