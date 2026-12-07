import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { MyTrips } from './my-trips';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { guest, reservation } from '../../testing/reservations';

describe('MyTrips', () => {
  let http: HttpTestingController;
  const open = vi.fn();

  async function render() {
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [MyTrips],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyTrips);
    http.expectOne('/api/v1/me/profile').flush(guest());
    http.expectOne('/api/v1/public/room-types').flush([{ id: 1, code: 'GVK', name: 'Gulf View King', maxOccupancy: 2, baseRate: 389, description: '' }]);
    http.expectOne('/api/v1/me/reservations').flush([
      reservation({ id: 1, confirmationCode: 'GSSOON0001' }, 1),
      reservation({ id: 2, confirmationCode: 'GSLATER002' }, 30),
      reservation({ id: 3, confirmationCode: 'GSOLD00003', status: 'CHECKED_OUT' }, -10),
    ]);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => http.verify());

  it('greets the guest and lists upcoming stays first, soonest first, then past ones', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(el.querySelector('h1')!.textContent).toContain('Hello, Amelia');
    expect(Array.from(el.querySelectorAll('[data-trip]')).map((t) => (t as HTMLElement).dataset['trip'])).toEqual(['1', '2', '3']);
    expect(el.querySelector('[data-trip="1"]')!.textContent).toContain('Gulf View King');
    expect(el.querySelector('[data-trip="3"] .cancel')).toBeNull();
  });

  it('cancelling tomorrow’s stay says the one-night fee first, then cancels', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(true) });

    (fixture.componentInstance as unknown as { cancel: (r: unknown) => void }).cancel(reservation({ id: 1 }, 1));

    expect(open).toHaveBeenCalledWith(ConfirmDialog, expect.objectContaining({
      data: expect.objectContaining({ message: expect.stringContaining('one night, $389.00') }),
    }));
    http.expectOne('/api/v1/me/reservations/1/cancel').flush(reservation({ id: 1, status: 'CANCELLED', cancellationFee: 389 }, 1));
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-trip="1"]').textContent).toContain('Cancellation fee $389.00');
  });

  it('cancelling a month ahead is free', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(false) });

    (fixture.componentInstance as unknown as { cancel: (r: unknown) => void }).cancel(reservation({ id: 2 }, 30));

    expect(open.mock.calls[0][1].data.message).toContain('It’s free');
    http.expectNone('/api/v1/me/reservations/2/cancel');
  });
});
