import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { MatTooltipModule } from '@angular/material/tooltip';
import { filter, switchMap } from 'rxjs';
import { Department, Employee, Shift } from '../core/api/models';
import { StaffService } from '../core/api/staff.service';
import { ConfirmData, ConfirmDialog } from '../shared/confirm-dialog';
import { addDays, isoDate } from '../shared/dates';
import { DEPARTMENTS, departmentLabel, shiftHours, shiftLabel, weekStart } from '../shared/shifts';
import { EmployeeDialog } from './employee-dialog';
import { ShiftDialog, ShiftDialogData } from './shift-dialog';

@Component({
  selector: 'app-staff',
  imports: [
    DatePipe,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatProgressBarModule,
    MatSelectModule,
    MatTabsModule,
    MatTooltipModule,
  ],
  templateUrl: './staff.html',
  styleUrl: './staff.scss',
})
export class Staff {
  private readonly api = inject(StaffService);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly today = isoDate(new Date());
  protected readonly week = signal(weekStart(new Date()));
  protected readonly department = signal<Department | 'ALL'>('ALL');
  protected readonly employees = signal<Employee[]>([]);
  protected readonly shifts = signal<Shift[]>([]);
  protected readonly loading = signal(false);
  protected readonly departments = DEPARTMENTS;
  protected readonly departmentLabel = departmentLabel;
  protected readonly shiftLabel = shiftLabel;

  protected readonly days = computed(() => Array.from({ length: 7 }, (_, i) => addDays(this.week(), i)));
  protected readonly inDepartment = computed(() =>
    this.employees().filter((e) => this.department() === 'ALL' || e.department === this.department()),
  );
  /** The roster shows active people, plus anyone inactive who still has a shift this week. */
  protected readonly rosterRows = computed(() => {
    const withShifts = new Set(this.shifts().map((s) => s.employeeId));
    return this.inDepartment().filter((e) => e.active || withShifts.has(e.id));
  });
  private readonly cells = computed(() => {
    const map = new Map<string, Shift[]>();
    for (const s of this.shifts()) {
      const key = `${s.employeeId}|${s.date}`;
      map.set(key, [...(map.get(key) ?? []), s]);
    }
    return map;
  });
  protected readonly hoursFor = computed(() => {
    const totals = new Map<number, number>();
    for (const s of this.shifts()) {
      totals.set(s.employeeId, (totals.get(s.employeeId) ?? 0) + shiftHours(s.startTime, s.endTime));
    }
    return totals;
  });

  constructor() {
    this.loadEmployees();
    this.loadRoster();
  }

  loadEmployees(): void {
    this.api.all().subscribe((people) => this.employees.set(people));
  }

  loadRoster(): void {
    this.loading.set(true);
    const from = isoDate(this.week());
    const to = isoDate(addDays(this.week(), 6));
    this.api.roster(from, to).subscribe({
      next: (shifts) => {
        this.shifts.set(shifts);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  shiftWeek(weeks: number): void {
    this.week.set(addDays(this.week(), 7 * weeks));
    this.loadRoster();
  }

  thisWeek(): void {
    this.week.set(weekStart(new Date()));
    this.loadRoster();
  }

  isToday(day: Date): boolean {
    return isoDate(day) === this.today;
  }

  cell(employee: Employee, day: Date): Shift[] {
    return this.cells().get(`${employee.id}|${isoDate(day)}`) ?? [];
  }

  /** Shifts can be added from today on, for active employees. */
  canAddOn(employee: Employee, day: Date): boolean {
    return employee.active && isoDate(day) >= this.today;
  }

  addShift(employee?: Employee, day?: Date): void {
    const data: ShiftDialogData = {
      employees: this.employees().filter((e) => e.active),
      employeeId: employee?.id,
      date: day ? isoDate(day) : undefined,
    };
    this.dialog
      .open(ShiftDialog, { data, width: '440px' })
      .afterClosed()
      .subscribe((shift?: Shift) => {
        if (shift) {
          this.snackBar.open(`Shift added for ${shift.employeeName}`, undefined, { duration: 3000 });
          this.loadRoster();
        }
      });
  }

  editEmployee(employee?: Employee): void {
    this.dialog
      .open(EmployeeDialog, { data: employee ?? null, width: '460px' })
      .afterClosed()
      .subscribe((saved?: Employee) => {
        if (saved) {
          this.snackBar.open(employee ? 'Employee updated' : `${saved.firstName} ${saved.lastName} added`, undefined, { duration: 3000 });
          this.loadEmployees();
        }
      });
  }

  deactivate(employee: Employee): void {
    const data: ConfirmData = {
      title: `Deactivate ${employee.firstName} ${employee.lastName}?`,
      message: "They can no longer be rostered or assigned tasks. Their past shifts and work stay on record. There's no reactivate in the app yet.",
      confirm: 'Deactivate',
      danger: true,
    };
    this.dialog
      .open(ConfirmDialog, { data, width: '440px' })
      .afterClosed()
      .pipe(
        filter((ok) => ok === true),
        switchMap(() => this.api.deactivate(employee.id)),
      )
      .subscribe((updated) => {
        this.employees.update((people) => people.map((e) => (e.id === updated.id ? updated : e)));
        this.snackBar.open(`${updated.firstName} deactivated`, undefined, { duration: 3000 });
      });
  }
}
