import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Checkout } from './checkout';
import { addDays, isoDate } from '../shared/dates';
import { fakeToken } from '../../testing/tokens';
import { reservation } from '../../testing/reservations';
import { stayOption } from '../../testing/stays';

describe('Checkout', () => {
  let http: HttpTestingController;
  const checkIn = isoDate(addDays(new Date(), 20));
  const checkOut = isoDate(addDays(new Date(), 23));

  async function render(ratePlan = 'BEST_AVAILABLE') {
    sessionStorage.setItem('gulfshore.token', fakeToken('GUEST', 'amelia.hart@example.com'));
    TestBed.configureTestingModule({ imports: [Checkout], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Checkout);
    for (const [key, value] of Object.entries({ roomTypeId: '1', ratePlan, checkIn, checkOut, adults: '2', children: '0' })) {
      fixture.componentRef.setInput(key, value);
    }
    await fixture.whenStable();
    const req = http.expectOne((r) => r.url === '/api/v1/public/stays');
    expect(req.request.params.get('checkIn')).toBe(checkIn);
    req.flush([stayOption()]);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  type Page = { card: string; confirm: () => void };

  it('shows the price from the API and the free-cancellation rule', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(el.querySelector('[data-testid=checkout-total]')!.textContent).toContain('$1,301.21');
    expect(el.querySelector('.price')!.textContent).toContain('$389.00 × 3 nights');
    expect(el.querySelector('[data-testid=policy]')!.textContent).toContain('Free cancellation until');
  });

  it('a declined card books nothing and says so; another card then books', async () => {
    const fixture = await render();
    const page = fixture.componentInstance as unknown as Page;

    page.card = 'tok_decline';
    page.confirm();
    const declined = http.expectOne('/api/v1/me/reservations');
    expect(declined.request.body).toEqual({ roomTypeId: 1, ratePlan: 'BEST_AVAILABLE', checkIn, checkOut, adults: 2, children: 0, cardToken: 'tok_decline' });
    declined.flush({ detail: 'Card declined by issuer' }, { status: 402, statusText: 'Payment Required' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-testid=checkout-error]').textContent).toContain('Card declined by issuer. Nothing was booked');
    expect(fixture.nativeElement.querySelector('[data-testid=confirmation-code]')).toBeNull();

    page.card = 'tok_visa';
    page.confirm();
    http.expectOne('/api/v1/me/reservations').flush(reservation({ confirmationCode: 'GSNEW12345' }));
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-testid=confirmation-code]').textContent).toBe('GSNEW12345');
  });

  it('says plainly when the room or rate in the link is no longer offered', async () => {
    sessionStorage.setItem('gulfshore.token', fakeToken('GUEST'));
    TestBed.configureTestingModule({ imports: [Checkout], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Checkout);
    fixture.componentRef.setInput('roomTypeId', '9');
    fixture.componentRef.setInput('checkIn', checkIn);
    fixture.componentRef.setInput('checkOut', checkOut);
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/v1/public/stays').flush([stayOption()]);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('isn’t available for these dates');
  });

  it('a non-refundable rate says one night is charged on cancelling', async () => {
    const el: HTMLElement = (await render('NON_REFUNDABLE')).nativeElement;

    expect(el.querySelector('[data-testid=policy]')!.textContent).toContain('Non-refundable');
    expect(el.querySelector('[data-testid=checkout-total]')!.textContent).toContain('$1,171.08');
  });
});
