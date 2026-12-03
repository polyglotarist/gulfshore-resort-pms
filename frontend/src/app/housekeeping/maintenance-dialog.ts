import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Room } from '../core/api/models';
import { HousekeepingService } from '../core/api/housekeeping.service';
import { RoomsService } from '../core/api/rooms.service';

/** Report a problem with a room. Pass a room to fix it, or nothing to let the user pick one. */
@Component({
  selector: 'app-maintenance-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Report a problem{{ data?.room ? ' in room ' + data!.room!.number : '' }}</h2>
    <form [formGroup]="form" (ngSubmit)="send()" novalidate>
      <mat-dialog-content>
        @if (!data?.room) {
          <mat-form-field appearance="outline">
            <mat-label>Room</mat-label>
            <mat-select formControlName="roomId">
              @for (r of rooms(); track r.id) { <mat-option [value]="r.id">{{ r.number }} · {{ r.roomTypeName }}</mat-option> }
            </mat-select>
            @if (form.controls.roomId.invalid) { <mat-error>Pick the room</mat-error> }
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>What's wrong?</mat-label>
          <textarea matInput rows="3" formControlName="notes" placeholder="Balcony slider stuck, sand in the track" cdkFocusInitial></textarea>
          <mat-hint align="end">{{ form.controls.notes.value.length }}/500</mat-hint>
          @if (form.controls.notes.hasError('required')) { <mat-error>Describe the problem</mat-error> }
          @else if (form.controls.notes.hasError('maxlength')) { <mat-error>Keep it under 500 characters</mat-error> }
        </mat-form-field>
        <p class="muted">The room goes out of order (unless a guest is in it) until maintenance is done and inspected.</p>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">Report</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content { display: flex; flex-direction: column; gap: 4px; padding-top: 8px; }
    .muted { color: var(--mat-sys-on-surface-variant); margin: 0; }
  `,
})
export class MaintenanceDialog {
  private readonly api = inject(HousekeepingService);
  private readonly ref = inject(MatDialogRef<MaintenanceDialog>);
  protected readonly data = inject<{ room?: Room } | null>(MAT_DIALOG_DATA, { optional: true });
  protected readonly rooms = signal<Room[]>([]);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    roomId: [this.data?.room?.id ?? (null as number | null), Validators.required],
    notes: ['', [Validators.required, Validators.maxLength(500)]],
  });

  constructor() {
    if (!this.data?.room) {
      inject(RoomsService).all().subscribe((rooms) => this.rooms.set(rooms));
    }
  }

  send(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const { roomId, notes } = this.form.getRawValue();
    this.api.reportMaintenance(roomId!, notes.trim()).subscribe({
      next: (task) => this.ref.close(task),
      error: () => this.saving.set(false),
    });
  }
}
