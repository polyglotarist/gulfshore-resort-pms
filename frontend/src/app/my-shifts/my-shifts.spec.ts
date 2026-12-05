import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MyShifts } from './my-shifts';
import { addDays, isoDate } from '../shared/dates';
import { shift } from '../../testing/staff';

describe('MyShifts', () => {
  let http: HttpTestingController;

  async function render() {
    TestBed.configureTestingModule({ imports: [MyShifts], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyShifts);
    return fixture;
  }

  it('lists the next two weeks with the total hours', async () => {
    const fixture = await render();
    const req = http.expectOne((r) => r.url === '/api/v1/staff/me/shifts');
    expect(req.request.params.get('from')).toBe(isoDate(new Date()));
    expect(req.request.params.get('to')).toBe(isoDate(addDays(new Date(), 14)));
    req.flush([shift(1, 4, isoDate(new Date())), shift(2, 4, isoDate(addDays(new Date(), 1)), { startTime: '23:00:00', endTime: '07:00:00', endsNextDay: true })]);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.total').textContent).toContain('16 hours over 2 shifts');
    expect(fixture.nativeElement.querySelectorAll('.shift.night').length).toBe(1);
  });

  it('explains a login with no employee record instead of an error', async () => {
    const fixture = await render();

    http.expectOne((r) => r.url === '/api/v1/staff/me/shifts').flush({ detail: 'Employee for user not found' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain("isn't linked to an employee record");
  });
});
