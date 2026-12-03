import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { forkJoin } from 'rxjs';
import { Room, RoomStatus, RoomType, Task } from '../core/api/models';
import { RoomsService } from '../core/api/rooms.service';
import { AuthService } from '../core/auth/auth.service';
import { STATUSES, statusInfo } from '../shared/room-status';
import { AddRoomDialog } from './add-room-dialog';
import { MaintenanceDialog } from '../housekeeping/maintenance-dialog';

@Component({
  selector: 'app-rooms',
  imports: [
    FormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatMenuModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatTableModule,
  ],
  templateUrl: './rooms.html',
  styleUrl: './rooms.scss',
})
export class Rooms {
  private readonly api = inject(RoomsService);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly rooms = signal<Room[] | null>(null);
  protected readonly types = signal<RoomType[]>([]);
  protected readonly failed = signal(false);
  /** Room status and inventory changes are for managers (the API allows ADMIN and MANAGER). */
  protected readonly canManage = inject(AuthService).hasAnyRole(['ADMIN', 'MANAGER']);

  protected readonly search = signal('');
  protected readonly status = signal<RoomStatus | 'ALL'>('ALL');
  protected readonly typeCode = signal<string>('ALL');
  protected readonly statuses = STATUSES;
  protected readonly statusInfo = statusInfo;
  protected readonly columns = ['number', 'floor', 'type', 'view', 'status', 'actions'];

  protected readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return (this.rooms() ?? []).filter(
      (room) =>
        (this.status() === 'ALL' || room.status === this.status()) &&
        (this.typeCode() === 'ALL' || room.roomTypeCode === this.typeCode()) &&
        (!term || room.number.toLowerCase().startsWith(term) || room.roomTypeName.toLowerCase().includes(term)),
    );
  });
  protected readonly countFor = computed(() => {
    const counts: Partial<Record<RoomStatus, number>> = {};
    for (const room of this.rooms() ?? []) {
      counts[room.status] = (counts[room.status] ?? 0) + 1;
    }
    return counts;
  });

  constructor() {
    forkJoin([this.api.all(), this.api.types()]).subscribe({
      next: ([rooms, types]) => {
        this.rooms.set(rooms);
        this.types.set(types);
      },
      error: () => this.failed.set(true),
    });
  }

  clearFilters(): void {
    this.search.set('');
    this.status.set('ALL');
    this.typeCode.set('ALL');
  }

  /** Out of order: maintenance. Back in service goes to VACANT_DIRTY so housekeeping checks the room before it is sold. */
  setStatus(room: Room, status: RoomStatus): void {
    this.api.setStatus(room.id, status).subscribe((updated) => {
      this.rooms.update((rooms) => rooms!.map((r) => (r.id === updated.id ? updated : r)));
      this.snackBar.open(`Room ${updated.number}: ${statusInfo(updated.status).label.toLowerCase()}`, undefined, { duration: 3000 });
    });
  }

  /** Anyone may report a problem; the room goes out of order unless a guest is in it. */
  reportProblem(room: Room): void {
    this.dialog
      .open(MaintenanceDialog, { data: { room }, width: '440px' })
      .afterClosed()
      .subscribe((task?: Task) => {
        if (task) {
          this.snackBar.open(`Maintenance logged for room ${room.number}`, undefined, { duration: 3000 });
          // show the room's new status
          this.api.all().subscribe((rooms) => this.rooms.set(rooms));
        }
      });
  }

  addRoom(): void {
    this.dialog
      .open(AddRoomDialog, { data: this.types(), width: '420px' })
      .afterClosed()
      .subscribe((created?: Room) => {
        if (created) {
          this.rooms.update((rooms) => [...rooms!, created].sort((a, b) => a.number.localeCompare(b.number, undefined, { numeric: true })));
          this.snackBar.open(`Room ${created.number} added`, undefined, { duration: 3000 });
        }
      });
  }
}
