import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { FolioPage } from './folio';
import { SendReceiptDialog } from '../receipts/send-receipt-dialog';
import { Role } from '../core/api/models';
import { folio } from '../../testing/folios';
import { reservation } from '../../testing/reservations';
import { fakeToken } from '../../testing/tokens';

type Page = {
  chargeForm: { setValue: (v: object) => void };
  paymentForm: { patchValue: (v: object) => void; getRawValue: () => { amount: number | null } };
  postCharge: () => void;
  takePayment: () => void;
  checkOut: () => void;
};

describe('FolioPage', () => {
  let http: HttpTestingController;
  let reservationCalls = 0;

  async function render(role: Role = 'RECEPTIONIST', f = folio(), status: 'CHECKED_IN' | 'CHECKED_OUT' = 'CHECKED_IN') {
    sessionStorage.setItem('gulfshore.token', fakeToken(role));
    TestBed.configureTestingModule({ imports: [FolioPage], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FolioPage);
    fixture.componentRef.setInput('id', '31');
    await fixture.whenStable();
    const calls = http.match('/api/v1/reservations/31');
    reservationCalls = calls.length;
    calls.forEach((r) => r.flush(reservation({ status })));
    http.expectOne('/api/v1/folios/by-reservation/31').flush(f);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('shows charges with tax, the balance, and offers to pay it all', async () => {
    const fixture = await render();
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('.lines tbody')!.textContent).toContain('Room 412, 3 nights');
    expect(el.querySelector('[data-balance]')!.textContent).toContain('$1,301.21');
    expect((fixture.componentInstance as unknown as Page).paymentForm.getRawValue().amount).toBe(1301.21);
    // balance due: no check-out yet
    expect(el.querySelector('button.check-out')).toBeNull();
  });

  it('posts a charge', async () => {
    const fixture = await render();
    const page = fixture.componentInstance as unknown as Page;

    page.chargeForm.setValue({ outlet: 'MINIBAR', description: ' Two mojitos ', amount: 24 });
    page.postCharge();
    const req = http.expectOne('/api/v1/folios/90/charges');

    expect(req.request.body).toEqual({ outlet: 'MINIBAR', description: 'Two mojitos', amount: 24 });
    req.flush(folio({ balance: 1328 }));
  });

  it('takes a card payment with the test token; cash sends no token', async () => {
    const fixture = await render();
    const page = fixture.componentInstance as unknown as Page;

    page.takePayment();
    const card = http.expectOne('/api/v1/folios/90/payments');
    expect(card.request.body).toEqual({ method: 'CARD', amount: 1301.21, cardToken: 'tok_visa' });
    card.flush(folio({ balance: 301.21, totalPaid: 1000 }));

    page.paymentForm.patchValue({ method: 'CASH', amount: 1.21 });
    page.takePayment();
    expect(http.expectOne('/api/v1/folios/90/payments').request.body).toEqual({ method: 'CASH', amount: 1.21 });
  });

  it('will not take more than the balance', async () => {
    const page = (await render()).componentInstance as unknown as Page;

    page.paymentForm.patchValue({ amount: 2000 });
    page.takePayment();

    http.expectNone('/api/v1/folios/90/payments');
  });

  it('checks out once the balance is paid', async () => {
    const fixture = await render('RECEPTIONIST', folio({ balance: 0, totalPaid: 1301.21 }));
    const button = fixture.nativeElement.querySelector('button.check-out') as HTMLButtonElement;
    expect(button).not.toBeNull();

    button.click();
    http.expectOne('/api/v1/front-desk/check-out/31').flush(reservation({ status: 'CHECKED_OUT' }));
    http.expectOne('/api/v1/folios/by-reservation/31').flush(folio({ balance: 0, status: 'SETTLED' }));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('button.check-out')).toBeNull();
    expect(fixture.nativeElement.querySelector('h1').textContent).toContain('Settled');
  });

  it('F&B staff can post a charge but not take payment, and never ask for the reservation', async () => {
    const el: HTMLElement = (await render('FNB_STAFF')).nativeElement;

    expect(el.textContent).toContain('Post a charge');
    expect(el.textContent).not.toContain('Take payment');
    expect(reservationCalls).toBe(0);
  });

  it('the desk can email or text the bill; F&B staff cannot', async () => {
    const fixture = await render();
    const open = vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue(undefined as never);
    fixture.nativeElement.querySelector('[data-send=email]').click();
    expect(open).toHaveBeenLastCalledWith(SendReceiptDialog, expect.objectContaining({ data: { source: 'bill', id: 90, channel: 'EMAIL' } }));
    fixture.nativeElement.querySelector('[data-send=text]').click();
    expect(open).toHaveBeenLastCalledWith(SendReceiptDialog, expect.objectContaining({ data: { source: 'bill', id: 90, channel: 'SMS' } }));

    TestBed.resetTestingModule();
    const outlet = await render('FNB_STAFF');
    expect(outlet.nativeElement.querySelector('[data-send]')).toBeNull();
  });
});
