import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { GuestDetail } from './guest-detail';
import { Role } from '../core/api/models';
import { page } from '../../testing/rooms';
import { guest, reservation } from '../../testing/reservations';
import { fakeToken } from '../../testing/tokens';

describe('GuestDetail', () => {
  let http: HttpTestingController;
  const open = vi.fn();

  async function render(role: Role = 'RECEPTIONIST') {
    sessionStorage.setItem('gulfshore.token', fakeToken(role));
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [GuestDetail],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(GuestDetail);
    fixture.componentRef.setInput('id', '7');
    await fixture.whenStable();
    http.expectOne('/api/v1/guests/7').flush(guest());
    const stays = http.expectOne((r) => r.url === '/api/v1/reservations');
    expect(stays.request.params.get('guestId')).toBe('7');
    stays.flush(page([reservation(), reservation({ id: 30, confirmationCode: 'GSOLD00001', status: 'CHECKED_OUT' }, -30)]));
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => sessionStorage.clear());

  it('shows the profile and the stays, with cancel only on confirmed ones', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(el.querySelector('h1')!.textContent).toContain('Amelia Hart');
    expect(el.querySelector('.facts')!.textContent).toContain('Shellfish');
    expect(el.querySelectorAll('tr.mat-mdc-row').length).toBe(2);
    expect(el.querySelectorAll('button[aria-label^="Cancel"]').length).toBe(1);
    expect(el.textContent).toContain('New booking');
  });

  it('cancels after confirming, and updates the row', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(true) });

    (fixture.nativeElement.querySelector('button[aria-label="Cancel GS7K2M9QXA"]') as HTMLButtonElement).click();
    expect(open.mock.calls[0][1].data.message).toContain('No fee');
    http.expectOne('/api/v1/reservations/31/cancel').flush(reservation({ status: 'CANCELLED', cancellationFee: 0 }));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('tr.mat-mdc-row .status-pill').textContent).toContain('Cancelled');
  });

  it('a concierge can look but not book, cancel or anonymise', async () => {
    const el: HTMLElement = (await render('CONCIERGE')).nativeElement;

    expect(el.textContent).not.toContain('New booking');
    expect(el.querySelector('button[aria-label^="Cancel"]')).toBeNull();
    expect(el.textContent).not.toContain('Anonymise');
  });

  it('a manager anonymises after confirming, then sees the erased profile', async () => {
    const fixture = await render('MANAGER');
    open.mockReturnValue({ afterClosed: () => of(true) });
    const anonymise = Array.from(fixture.nativeElement.querySelectorAll('button')).find((b) => (b as HTMLElement).textContent!.includes('Anonymise')) as HTMLButtonElement;

    anonymise.click();
    http.expectOne((r) => r.method === 'DELETE' && r.url === '/api/v1/guests/7').flush(null);
    http.expectOne('/api/v1/guests/7').flush(guest({ firstName: 'Anonymised', lastName: 'Guest', anonymised: true }));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.anonymised').textContent).toContain('erased');
  });
});
