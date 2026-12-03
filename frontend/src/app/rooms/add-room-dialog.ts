import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { RoomType } from '../core/api/models';
import { RoomsService } from '../core/api/rooms.service';

@Component({
  selector: 'app-add-room-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Add a room</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <mat-form-field appearance="outline">
          <mat-label>Room number</mat-label>
          <input matInput formControlName="number" placeholder="916" cdkFocusInitial />
          @if (form.controls.number.hasError('required')) {
            <mat-error>Room number is required</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Floor</mat-label>
          <input matInput type="number" formControlName="floor" min="1" />
          @if (form.controls.floor.invalid) {
            <mat-error>Floor must be 1 or higher</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Room type</mat-label>
          <mat-select formControlName="roomTypeId">
            @for (t of types; track t.id) {
              <mat-option [value]="t.id">{{ t.name }} · sleeps {{ t.maxOccupancy }}</mat-option>
            }
          </mat-select>
          @if (form.controls.roomTypeId.hasError('required')) {
            <mat-error>Pick a room type</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>View</mat-label>
          <mat-select formControlName="viewType">
            <mat-option value="GULF">Gulf</mat-option>
            <mat-option value="BAY">Bay</mat-option>
          </mat-select>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">Add room</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content { display: flex; flex-direction: column; gap: 4px; padding-top: 8px; }
  `,
})
export class AddRoomDialog {
  private readonly api = inject(RoomsService);
  private readonly ref = inject(MatDialogRef<AddRoomDialog>);
  protected readonly types = inject<RoomType[]>(MAT_DIALOG_DATA);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    number: ['', [Validators.required, Validators.maxLength(10)]],
    floor: [1, [Validators.required, Validators.min(1)]],
    roomTypeId: [null as number | null, Validators.required],
    viewType: ['GULF'],
  });

  save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const value = this.form.getRawValue();
    // The error interceptor shows the API's reason (e.g. "Room 916 already exists"); the dialog stays open
    this.api.create({ ...value, number: value.number.trim(), roomTypeId: value.roomTypeId! }).subscribe({
      next: (room) => this.ref.close(room),
      error: () => this.saving.set(false),
    });
  }
}
