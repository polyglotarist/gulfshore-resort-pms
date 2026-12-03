import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ReservationDetail } from './reservation-detail';
import { Reservation } from '../core/api/models';
import { reservation } from '../../testing/reservations';
import { fakeToken } from '../../testing/tokens';

describe('ReservationDetail', () => {
  let http: HttpTestingController;
  const open = vi.fn();

  async function render(r: Reservation) {
    sessionStorage.setItem('gulfshore.token', fakeToken('RECEPTIONIST'));
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [ReservationDetail],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ReservationDetail);
    fixture.componentRef.setInput('id', String(r.id));
    await fixture.whenStable();
    http.expectOne(`/api/v1/reservations/${r.id}`).flush(r);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => sessionStorage.clear());

  it('shows the stay, the rate and when cancelling becomes chargeable', async () => {
    const el: HTMLElement = (await render(reservation())).nativeElement;

    expect(el.querySelector('h1')!.textContent).toContain('GS7K2M9QXA');
    expect(el.textContent).toContain('$1,167.00');
    expect(el.textContent).toContain('Best available');
    expect(el.textContent).toContain('Free until');
  });

  it('warns that a late cancellation costs a night, and posts the fee', async () => {
    const fixture = await render(reservation({}, 1));
    expect(fixture.nativeElement.textContent).toContain('Late: one night ($389.00)');
    open.mockReturnValue({ afterClosed: () => of(true) });

    (fixture.nativeElement.querySelector('button.cancel') as HTMLButtonElement).click();
    expect(open.mock.calls[0][1].data.message).toContain('$389.00 (one night)');
    http.expectOne('/api/v1/reservations/31/cancel').flush(reservation({ status: 'CANCELLED', cancellationFee: 389 }, 1));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.status-pill').textContent).toContain('Cancelled');
    expect(fixture.nativeElement.querySelector('button.cancel')).toBeNull();
  });

  it('does nothing when the user keeps the reservation', async () => {
    const fixture = await render(reservation());
    open.mockReturnValue({ afterClosed: () => of(false) });

    (fixture.nativeElement.querySelector('button.cancel') as HTMLButtonElement).click();

    http.expectNone('/api/v1/reservations/31/cancel');
  });
});
