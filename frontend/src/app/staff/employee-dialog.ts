import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Department, Employee } from '../core/api/models';
import { StaffService } from '../core/api/staff.service';
import { DEPARTMENTS } from '../shared/shifts';

/** New employee (no data) or edit one. A login is linked by an admin in the API; editing keeps the existing link. */
@Component({
  selector: 'app-employee-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>{{ data ? 'Edit ' + data.firstName : 'New employee' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <div class="names">
          <mat-form-field appearance="outline">
            <mat-label>First name</mat-label>
            <input matInput formControlName="firstName" />
            @if (form.controls.firstName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Last name</mat-label>
            <input matInput formControlName="lastName" />
            @if (form.controls.lastName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
        </div>
        <mat-form-field appearance="outline">
          <mat-label>Department</mat-label>
          <mat-select formControlName="department">
            @for (d of departments; track d.value) { <mat-option [value]="d.value">{{ d.label }}</mat-option> }
          </mat-select>
          @if (form.controls.department.invalid) { <mat-error>Pick a department</mat-error> }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Position</mat-label>
          <input matInput formControlName="position" placeholder="Room Attendant" />
          @if (form.controls.position.invalid) { <mat-error>Required</mat-error> }
        </mat-form-field>
        @if (data?.email) { <p class="muted">Logs in as {{ data!.email }}</p> }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">{{ data ? 'Save' : 'Add employee' }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content { display: flex; flex-direction: column; gap: 4px; padding-top: 8px; }
    .names { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .muted { color: var(--mat-sys-on-surface-variant); margin: 0; }
  `,
})
export class EmployeeDialog {
  private readonly api = inject(StaffService);
  private readonly ref = inject(MatDialogRef<EmployeeDialog>);
  protected readonly data = inject<Employee | null>(MAT_DIALOG_DATA, { optional: true });
  protected readonly departments = DEPARTMENTS;
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    firstName: [this.data?.firstName ?? '', [Validators.required, Validators.maxLength(100)]],
    lastName: [this.data?.lastName ?? '', [Validators.required, Validators.maxLength(100)]],
    department: [this.data?.department ?? (null as Department | null), Validators.required],
    position: [this.data?.position ?? '', [Validators.required, Validators.maxLength(100)]],
  });

  save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const request = { firstName: v.firstName.trim(), lastName: v.lastName.trim(), department: v.department!, position: v.position.trim() };
    this.saving.set(true);
    (this.data ? this.api.update(this.data.id, request) : this.api.create(request)).subscribe({
      next: (employee) => this.ref.close(employee),
      error: () => this.saving.set(false),
    });
  }
}
