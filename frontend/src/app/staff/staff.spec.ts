import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Staff } from './staff';
import { ShiftDialog } from './shift-dialog';
import { addDays, isoDate } from '../shared/dates';
import { weekStart } from '../shared/shifts';
import { page } from '../../testing/rooms';
import { employee, shift } from '../../testing/staff';

describe('Staff', () => {
  let http: HttpTestingController;
  const open = vi.fn();
  const monday = weekStart(new Date());
  const sunday = addDays(monday, 6);
  const people = [
    employee(4),
    employee(6, { firstName: 'Dev', lastName: 'Patel', department: 'FRONT_OFFICE', position: 'Night Auditor', email: 'receptionist@gulfshore.test' }),
    employee(7, { firstName: 'Old', lastName: 'Timer', active: false }),
  ];

  async function render() {
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [Staff],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Staff);
    http.expectOne((r) => r.url === '/api/v1/staff/employees').flush(page(people));
    answerRoster();
    await fixture.whenStable();
    return fixture;
  }

  function answerRoster(from = monday) {
    const req = http.expectOne((r) => r.url === '/api/v1/staff/shifts');
    expect(req.request.params.get('from')).toBe(isoDate(from));
    expect(req.request.params.get('to')).toBe(isoDate(addDays(from, 6)));
    req.flush([
      shift(1, 4, isoDate(monday)),
      shift(2, 6, isoDate(sunday), { startTime: '23:00:00', endTime: '07:00:00', endsNextDay: true }),
    ]);
  }

  it('shows the week: active people as rows, shifts in their day, hours per person', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(el.querySelectorAll('.roster tbody tr').length).toBe(2);
    expect(el.querySelector('[data-shift="1"]')!.textContent).toBe('07:00–15:00');
    expect(el.querySelector('[data-shift="2"]')!.textContent).toBe('23:00–07:00 (+1)');
    expect(el.querySelector('[data-shift="2"]')!.classList).toContain('night');
    expect(el.querySelector('[data-employee="6"] .hours')!.textContent!.trim()).toBe('8');
  });

  it('filters by department', async () => {
    const fixture = await render();
    (fixture.componentInstance as unknown as { department: { set: (d: string) => void } }).department.set('FRONT_OFFICE');
    await fixture.whenStable();

    expect(Array.from(fixture.nativeElement.querySelectorAll('.roster tbody tr')).map((r) => (r as HTMLElement).dataset['employee'])).toEqual(['6']);
  });

  it('moves a week at a time', async () => {
    const fixture = await render();

    (fixture.componentInstance as unknown as { shiftWeek: (n: number) => void }).shiftWeek(1);
    answerRoster(addDays(monday, 7));
  });

  it('adds a shift from an empty day with the person and date filled in, only active people offered', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(shift(3, 4, isoDate(sunday))) });
    const staff = fixture.componentInstance as unknown as { addShift: (e: unknown, d: Date) => void };

    staff.addShift(people[0], sunday);

    expect(open).toHaveBeenCalledWith(ShiftDialog, expect.objectContaining({ data: { employees: [people[0], people[1]], employeeId: 4, date: isoDate(sunday) } }));
    answerRoster();
  });

  it('deactivates after confirming', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(true) });

    (fixture.componentInstance as unknown as { deactivate: (e: unknown) => void }).deactivate(people[0]);
    http.expectOne('/api/v1/staff/employees/4/deactivate').flush({ ...people[0], active: false });
    await fixture.whenStable();

    // still on the roster this week (they have a shift), marked inactive
    expect(fixture.nativeElement.querySelector('[data-employee="4"] .who').textContent).toContain('inactive');
  });
});
