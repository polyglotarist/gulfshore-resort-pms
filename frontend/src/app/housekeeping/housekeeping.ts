import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import { Employee, Task, TaskStatus } from '../core/api/models';
import { HousekeepingService } from '../core/api/housekeeping.service';
import { StaffService } from '../core/api/staff.service';
import { AuthService } from '../core/auth/auth.service';
import { addDays, isoDate } from '../shared/dates';
import { TASK_COLUMNS, TASK_TYPES, byPriority } from '../shared/tasks';
import { MaintenanceDialog } from './maintenance-dialog';

type View = 'mine' | 'board';

@Component({
  selector: 'app-housekeeping',
  imports: [DatePipe, NgTemplateOutlet, MatButtonModule, MatButtonToggleModule, MatCardModule, MatIconModule, MatMenuModule, MatProgressBarModule],
  templateUrl: './housekeeping.html',
  styleUrl: './housekeeping.scss',
})
export class Housekeeping {
  private readonly api = inject(HousekeepingService);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthService);

  /** Managers assign and inspect; housekeepers work their own list. */
  protected readonly isManager = this.auth.hasAnyRole(['ADMIN', 'MANAGER']);
  protected readonly isHousekeeper = this.auth.hasAnyRole(['HOUSEKEEPER']);
  protected readonly view = signal<View>(this.isHousekeeper ? 'mine' : 'board');

  protected readonly today = addDays(new Date(), 0);
  protected readonly day = signal(this.today);
  protected readonly tasks = signal<Task[]>([]);
  protected readonly myTasks = signal<Task[]>([]);
  protected readonly housekeepers = signal<Employee[]>([]);
  protected readonly loading = signal(false);
  protected readonly busy = signal<number | null>(null);

  protected readonly columns = TASK_COLUMNS;
  protected readonly isToday = computed(() => isoDate(this.day()) === isoDate(this.today));
  protected readonly byStatus = computed(() => {
    const groups: Record<TaskStatus, Task[]> = { PENDING: [], IN_PROGRESS: [], DONE: [], INSPECTED: [] };
    for (const task of this.tasks()) {
      groups[task.status].push(task);
    }
    Object.values(groups).forEach((list) => list.sort(byPriority));
    return groups;
  });
  protected readonly unassigned = computed(() => this.tasks().filter((t) => t.status === 'PENDING' && !t.assignedToId).length);

  constructor() {
    if (this.isManager) {
      inject(StaffService).activeIn('HOUSEKEEPING').subscribe((people) => this.housekeepers.set(people));
    }
    this.load();
  }

  load(): void {
    this.loading.set(true);
    const done = () => this.loading.set(false);
    if (this.view() === 'mine') {
      this.api.mine().subscribe({ next: (tasks) => { this.myTasks.set([...tasks].sort(byPriority)); done(); }, error: done });
    } else {
      this.api.forDay(isoDate(this.day())).subscribe({ next: (tasks) => { this.tasks.set(tasks); done(); }, error: done });
    }
  }

  typeOf(task: Task) {
    return TASK_TYPES[task.type];
  }

  setView(view: View): void {
    this.view.set(view);
    this.load();
  }

  shift(days: number): void {
    this.day.set(addDays(this.day(), days));
    this.load();
  }

  goToday(): void {
    this.day.set(this.today);
    this.load();
  }

  assign(task: Task, person: Employee): void {
    this.run(task, this.api.assign(task.id, person.id), `Room ${task.roomNumber} assigned to ${person.firstName}`);
  }

  start(task: Task): void {
    this.run(task, this.api.start(task.id), `Room ${task.roomNumber} started`);
  }

  complete(task: Task): void {
    this.run(task, this.api.complete(task.id), `Room ${task.roomNumber} done, awaiting inspection`);
  }

  inspect(task: Task): void {
    this.run(task, this.api.inspect(task.id), `Room ${task.roomNumber} inspected`);
  }

  reportProblem(): void {
    this.dialog
      .open(MaintenanceDialog, { width: '440px' })
      .afterClosed()
      .subscribe((task?: Task) => {
        if (task) {
          this.snackBar.open(`Maintenance logged for room ${task.roomNumber}`, undefined, { duration: 4000 });
          this.load();
        }
      });
  }

  /** Runs a task action, then shows the updated task in place. */
  private run(task: Task, call: Observable<Task>, message: string): void {
    this.busy.set(task.id);
    call.subscribe({
      next: (updated) => {
        this.busy.set(null);
        const swap = (list: Task[]) => list.map((t) => (t.id === updated.id ? updated : t));
        this.tasks.update(swap);
        // a finished task leaves "my open tasks"
        this.myTasks.update((list) => swap(list).filter((t) => t.status === 'PENDING' || t.status === 'IN_PROGRESS'));
        this.snackBar.open(message, undefined, { duration: 3000 });
      },
      error: () => this.busy.set(null),
    });
  }
}
