import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Housekeeping } from './housekeeping';
import { Role, Task } from '../core/api/models';
import { isoDate } from '../shared/dates';
import { page } from '../../testing/rooms';
import { task } from '../../testing/tasks';
import { fakeToken } from '../../testing/tokens';

describe('Housekeeping', () => {
  let http: HttpTestingController;
  const open = vi.fn();

  const dayTasks: Task[] = [
    task(1, '305', { priority: 'LOW', type: 'TURNDOWN' }),
    task(2, '101', { priority: 'HIGH', notes: 'Late checkout, VIP arriving 3pm' }),
    task(3, '204', { status: 'IN_PROGRESS', assignedToId: 4, assignedToName: 'Marisol Reyes' }),
    task(4, '110', { status: 'DONE', assignedToId: 4, assignedToName: 'Marisol Reyes' }),
  ];

  async function render(role: Role) {
    sessionStorage.setItem('gulfshore.token', fakeToken(role));
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [Housekeeping],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Housekeeping);
    if (role === 'MANAGER') {
      const staff = http.expectOne((r) => r.url === '/api/v1/staff/employees');
      expect(staff.request.params.get('department')).toBe('HOUSEKEEPING');
      staff.flush(page([
        { id: 4, firstName: 'Marisol', lastName: 'Reyes', department: 'HOUSEKEEPING', position: 'Room Attendant', email: null, active: true },
        { id: 5, firstName: 'Old', lastName: 'Timer', department: 'HOUSEKEEPING', position: 'Room Attendant', email: null, active: false },
      ]));
    }
    await fixture.whenStable();
    return fixture;
  }

  function answerDay() {
    const req = http.expectOne((r) => r.url === '/api/v1/housekeeping/tasks');
    expect(req.request.params.get('date')).toBe(isoDate(new Date()));
    req.flush(page(dayTasks));
  }

  const column = (el: HTMLElement, status: string) =>
    Array.from(el.querySelectorAll(`[data-column=${status}] .room`)).map((r) => r.textContent!.trim());

  afterEach(() => sessionStorage.clear());

  it('a manager sees the day in columns, urgent first, with the unassigned count', async () => {
    const fixture = await render('MANAGER');
    answerDay();
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(column(el, 'PENDING')).toEqual(['101', '305']);
    expect(column(el, 'IN_PROGRESS')).toEqual(['204']);
    expect(column(el, 'DONE')).toEqual(['110']);
    expect(el.querySelector('.page-subtitle')!.textContent).toContain('2 unassigned');
    expect(el.querySelector('[data-task="4"] button.inspect')).not.toBeNull();
    // only active housekeepers can be picked
    expect((fixture.componentInstance as unknown as { housekeepers: () => unknown[] }).housekeepers().length).toBe(1);
  });

  it('a manager assigns, and the card updates in place', async () => {
    const fixture = await render('MANAGER');
    answerDay();
    const board = fixture.componentInstance as unknown as { assign: (t: Task, p: unknown) => void };

    board.assign(dayTasks[1], { id: 4, firstName: 'Marisol' });
    const req = http.expectOne('/api/v1/housekeeping/tasks/2/assign');
    expect(req.request.body).toEqual({ employeeId: 4 });
    req.flush({ ...dayTasks[1], assignedToId: 4, assignedToName: 'Marisol Reyes' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[data-task="2"] .who').textContent).toContain('Marisol Reyes');
  });

  it('inspecting moves the card to the Inspected column', async () => {
    const fixture = await render('MANAGER');
    answerDay();
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('[data-task="4"] button.inspect') as HTMLButtonElement).click();
    http.expectOne('/api/v1/housekeeping/tasks/4/inspect').flush({ ...dayTasks[3], status: 'INSPECTED' });
    await fixture.whenStable();

    expect(column(fixture.nativeElement, 'INSPECTED')).toEqual(['110']);
  });

  it('a housekeeper starts on their own list; a finished task drops off it', async () => {
    const fixture = await render('HOUSEKEEPER');
    http.expectOne('/api/v1/housekeeping/tasks/mine').flush([dayTasks[2], dayTasks[1]]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(Array.from(el.querySelectorAll('.mine .room')).map((r) => r.textContent!.trim())).toEqual(['101', '204']);
    // housekeepers can't inspect or assign
    expect(el.querySelector('button.inspect, button.assign')).toBeNull();

    (el.querySelector('[data-task="3"] button.complete') as HTMLButtonElement).click();
    http.expectOne('/api/v1/housekeeping/tasks/3/complete').flush({ ...dayTasks[2], status: 'DONE' });
    await fixture.whenStable();

    expect(Array.from(el.querySelectorAll('.mine .room')).map((r) => r.textContent!.trim())).toEqual(['101']);
  });

  it('reporting a problem reloads the board', async () => {
    const fixture = await render('MANAGER');
    answerDay();
    open.mockReturnValue({ afterClosed: () => of(task(9, '412', { type: 'MAINTENANCE', priority: 'HIGH' })) });

    (fixture.componentInstance as unknown as { reportProblem: () => void }).reportProblem();

    answerDay();
  });
});
