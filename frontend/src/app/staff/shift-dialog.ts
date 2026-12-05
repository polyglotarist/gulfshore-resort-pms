import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Employee } from '../core/api/models';
import { StaffService } from '../core/api/staff.service';
import { isoDate } from '../shared/dates';
import { endsNextDay, shiftHours } from '../shared/shifts';

export interface ShiftDialogData {
  employees: Employee[];
  employeeId?: number;
  date?: string;
}

/** The API's longest shift. */
const MAX_HOURS = 16;

@Component({
  selector: 'app-shift-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Add a shift</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <mat-form-field appearance="outline">
          <mat-label>Employee</mat-label>
          <mat-select formControlName="employeeId">
            @for (e of data.employees; track e.id) { <mat-option [value]="e.id">{{ e.firstName }} {{ e.lastName }} · {{ e.position }}</mat-option> }
          </mat-select>
          @if (form.controls.employeeId.invalid) { <mat-error>Pick who works it</mat-error> }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Date</mat-label>
          <input matInput type="date" formControlName="date" [min]="today" />
          @if (form.controls.date.invalid) { <mat-error>Today or later</mat-error> }
        </mat-form-field>
        <div class="times">
          <mat-form-field appearance="outline">
            <mat-label>Start</mat-label>
            <input matInput type="time" formControlName="startTime" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>End</mat-label>
            <input matInput type="time" formControlName="endTime" />
          </mat-form-field>
        </div>
        <p class="hint" [class.problem]="!!problem()" data-hint>
          {{ problem() ?? hours() + ' hours' + (overnight() ? ', ends the next morning' : '') }}
        </p>
        <mat-form-field appearance="outline">
          <mat-label>Notes</mat-label>
          <input matInput formControlName="notes" placeholder="Covering for Ana" />
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">Add shift</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content { display: flex; flex-direction: column; gap: 4px; padding-top: 8px; }
    .times { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .hint { margin: 0 0 12px; color: var(--mat-sys-on-surface-variant); }
    .hint.problem { color: var(--mat-sys-error); }
  `,
})
export class ShiftDialog {
  private readonly api = inject(StaffService);
  private readonly ref = inject(MatDialogRef<ShiftDialog>);
  protected readonly data = inject<ShiftDialogData>(MAT_DIALOG_DATA);
  protected readonly today = isoDate(new Date());
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    employeeId: [this.data.employeeId ?? (null as number | null), Validators.required],
    date: [this.data.date ?? this.today, Validators.required],
    startTime: ['07:00', Validators.required],
    endTime: ['15:00', Validators.required],
    notes: ['', Validators.maxLength(255)],
  });

  private readonly times = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });
  protected readonly hours = computed(() => shiftHours(this.times().startTime ?? '', this.times().endTime ?? ''));
  protected readonly overnight = computed(() => endsNextDay(this.times().startTime ?? '', this.times().endTime ?? ''));
  /** The same rules the API applies, said before saving. */
  protected readonly problem = computed(() => {
    const { startTime, endTime, date } = this.times();
    if (!startTime || !endTime) {
      return 'Set a start and an end time';
    }
    if (startTime.slice(0, 5) === endTime.slice(0, 5)) {
      return 'A shift must end at a different time than it starts';
    }
    if (this.hours() > MAX_HOURS) {
      return `A shift can't be longer than ${MAX_HOURS} hours`;
    }
    if (date && date < this.today) {
      return "Shifts can't be added in the past";
    }
    return null;
  });

  save(): void {
    if (this.form.invalid || this.problem() || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .addShift({ employeeId: value.employeeId!, date: value.date, startTime: value.startTime, endTime: value.endTime, notes: value.notes.trim() || null })
      .subscribe({
        next: (shift) => this.ref.close(shift),
        // e.g. an overlapping shift: the API's message is shown and the dialog stays open
        error: () => this.saving.set(false),
      });
  }
}
