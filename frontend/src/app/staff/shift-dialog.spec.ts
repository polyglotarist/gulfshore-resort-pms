import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { ShiftDialog } from './shift-dialog';
import { addDays, isoDate } from '../shared/dates';
import { employee, shift } from '../../testing/staff';

describe('ShiftDialog', () => {
  const close = vi.fn();
  let http: HttpTestingController;
  const tomorrow = isoDate(addDays(new Date(), 1));

  async function render() {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [ShiftDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { employees: [employee(4)], employeeId: 4, date: tomorrow } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ShiftDialog);
    await fixture.whenStable();
    return fixture;
  }

  type Dialog = { form: { patchValue: (v: object) => void }; save: () => void };

  it('adds a night shift, saying it ends the next morning', async () => {
    const fixture = await render();
    const dialog = fixture.componentInstance as unknown as Dialog;

    dialog.form.patchValue({ startTime: '23:00', endTime: '07:00', notes: ' Night audit ' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-hint]').textContent).toContain('8 hours, ends the next morning');

    dialog.save();
    const req = http.expectOne('/api/v1/staff/shifts');
    expect(req.request.body).toEqual({ employeeId: 4, date: tomorrow, startTime: '23:00', endTime: '07:00', notes: 'Night audit' });
    req.flush(shift(1, 4, tomorrow, { startTime: '23:00:00', endTime: '07:00:00', endsNextDay: true }));
    expect(close).toHaveBeenCalled();
  });

  it('refuses a shift over 16 hours or with equal times before calling the API', async () => {
    const fixture = await render();
    const dialog = fixture.componentInstance as unknown as Dialog;

    dialog.form.patchValue({ startTime: '06:00', endTime: '23:00' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-hint]').textContent).toContain("can't be longer than 16 hours");
    dialog.save();

    dialog.form.patchValue({ startTime: '09:00', endTime: '09:00' });
    dialog.save();

    http.expectNone('/api/v1/staff/shifts');
  });

  it('stays open when the API finds an overlap', async () => {
    const dialog = (await render()).componentInstance as unknown as Dialog;

    dialog.save();
    http.expectOne('/api/v1/staff/shifts').flush({ detail: 'The employee already has an overlapping shift' }, { status: 409, statusText: 'Conflict' });

    expect(close).not.toHaveBeenCalled();
  });
});
