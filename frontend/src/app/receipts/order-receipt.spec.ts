import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { OrderReceipt } from './order-receipt';
import { SendReceiptDialog } from './send-receipt-dialog';
import { receipt } from '../../testing/orders';

describe('OrderReceipt', () => {
  let http: HttpTestingController;

  async function render(guest: boolean) {
    TestBed.configureTestingModule({ imports: [OrderReceipt], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(OrderReceipt);
    fixture.componentRef.setInput('id', '9');
    fixture.componentRef.setInput('guest', guest);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => http.verify());

  it('staff see the receipt with tax, total and how it was paid, and can print it', async () => {
    const fixture = await render(false);
    http.expectOne('/api/v1/dining/orders/9/receipt').flush(receipt());
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('[data-receipt-number]')!.textContent).toContain('RS-000009');
    expect(el.textContent).toContain('Key Lime Pie');
    expect(el.querySelector('[data-total]')!.textContent).toContain('$31.22');
    expect(el.querySelector('[data-settlement]')!.textContent).toContain('Paid by card');
    expect(el.querySelector('[data-settlement]')!.textContent).toContain('MOCK-1234ABCD');

    const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
    (Array.from(el.querySelectorAll('button')).find((b) => b.textContent!.includes('Print')) as HTMLButtonElement).click();
    expect(print).toHaveBeenCalled();
    print.mockRestore();
  });

  it('a guest gets theirs from their own endpoint; a room charge says it is on the bill', async () => {
    const fixture = await render(true);
    http.expectOne('/api/v1/me/orders/9/receipt').flush(receipt({ settlement: 'ROOM_CHARGE', paymentRef: null }));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[data-settlement]').textContent).toContain('payable at check-out');
  });

  it('offers to email or text it', async () => {
    const fixture = await render(true);
    http.expectOne('/api/v1/me/orders/9/receipt').flush(receipt());
    await fixture.whenStable();
    const open = vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue(undefined as never);
    const button = (label: string) =>
      Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>).find((b) => b.textContent!.includes(label))!;

    button('Email').click();
    expect(open).toHaveBeenLastCalledWith(SendReceiptDialog, expect.objectContaining({ data: { source: 'my-order', id: 9, channel: 'EMAIL' } }));
    button('Text').click();
    expect(open).toHaveBeenLastCalledWith(SendReceiptDialog, expect.objectContaining({ data: { source: 'my-order', id: 9, channel: 'SMS' } }));
  });

  it("someone else's receipt is simply not found", async () => {
    const fixture = await render(true);
    http.expectOne('/api/v1/me/orders/9/receipt').flush({ detail: 'Order 9 not found' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('No such receipt');
  });
});
