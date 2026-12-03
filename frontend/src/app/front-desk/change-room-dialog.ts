import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatRadioModule } from '@angular/material/radio';
import { forkJoin, map, of } from 'rxjs';
import { Reservation, Room, RoomType } from '../core/api/models';
import { FrontDeskService } from '../core/api/front-desk.service';
import { RoomsService } from '../core/api/rooms.service';
import { addDays, isoDate, parseIsoDate } from '../shared/dates';

interface Option {
  type: RoomType;
  rooms: Room[];
}

/**
 * Rooms the reservation could move to: a type the party fits, free for the rest of the stay,
 * and, for a guest already in house, clean and ready now.
 */
@Component({
  selector: 'app-change-room-dialog',
  imports: [MatButtonModule, MatDialogModule, MatIconModule, MatProgressBarModule, MatRadioModule],
  template: `
    <h2 mat-dialog-title>Change room</h2>
    <mat-dialog-content>
      <p>{{ data.guestName }} is in room <strong>{{ data.roomNumber }}</strong> ({{ data.roomTypeCode }}). The rate stays the same.</p>
      @if (!options()) {
        <mat-progress-bar mode="indeterminate" />
      } @else if (options()!.length === 0) {
        <p class="muted">No other room is free{{ inHouse ? ' and ready' : '' }} for this stay.</p>
      } @else {
        <mat-radio-group [value]="roomId()" (change)="roomId.set($event.value)" aria-label="New room">
          @for (o of options(); track o.type.id) {
            <h3>{{ o.type.name }} <span class="muted">· sleeps {{ o.type.maxOccupancy }}</span></h3>
            <div class="rooms">
              @for (r of o.rooms; track r.id) {
                <mat-radio-button [value]="r.id">{{ r.number }}</mat-radio-button>
              }
            </div>
          }
        </mat-radio-group>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button (click)="move()" [disabled]="roomId() === null || saving()">Move guest</button>
    </mat-dialog-actions>
  `,
  styles: `
    h3 { font: var(--mat-sys-title-small); margin: 12px 0 4px; }
    .rooms { display: flex; flex-wrap: wrap; gap: 0 8px; }
    .muted { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class ChangeRoomDialog {
  private readonly rooms = inject(RoomsService);
  private readonly frontDesk = inject(FrontDeskService);
  private readonly ref = inject(MatDialogRef<ChangeRoomDialog>);
  protected readonly data = inject<Reservation>(MAT_DIALOG_DATA);

  protected readonly inHouse = this.data.status === 'CHECKED_IN';
  protected readonly options = signal<Option[] | null>(null);
  protected readonly roomId = signal<number | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    const party = this.data.adults + this.data.children;
    // availability can't start in the past: an in-house guest moves for the rest of the stay
    const today = addDays(new Date(), 0);
    const from = parseIsoDate(this.data.checkIn)! < today ? today : parseIsoDate(this.data.checkIn)!;
    this.rooms.types().subscribe((types) => {
      const fitting = types.filter((t) => t.maxOccupancy >= party);
      const lookups = fitting.map((type) =>
        this.rooms.available(type.id, isoDate(from), this.data.checkOut).pipe(
          map((rooms) => ({
            type,
            rooms: rooms.filter((r) => r.id !== this.data.roomId && (!this.inHouse || r.status === 'VACANT_CLEAN')),
          })),
        ),
      );
      (lookups.length ? forkJoin(lookups) : of([])).subscribe((options) => this.options.set(options.filter((o) => o.rooms.length > 0)));
    });
  }

  move(): void {
    this.saving.set(true);
    this.frontDesk.changeRoom(this.data.id, this.roomId()!).subscribe({
      next: (moved) => this.ref.close(moved),
      error: () => this.saving.set(false),
    });
  }
}
