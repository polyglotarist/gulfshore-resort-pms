import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MatSelectHarness } from '@angular/material/select/testing';
import { MatTabGroupHarness } from '@angular/material/tabs/testing';
import { Dining } from './dining';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { DeliverDialog } from './deliver-dialog';
import { Role, RoomServiceOrder } from '../core/api/models';
import { order } from '../../testing/orders';
import { isoDate } from '../shared/dates';
import { fakeToken } from '../../testing/tokens';

describe('Dining', () => {
  let http: HttpTestingController;

  /** What the delivery dialog closes with; undefined is "Not yet". */
  let delivered: RoomServiceOrder | undefined;
  const open = vi.fn(() => ({ afterClosed: () => of(delivered) }));

  async function render(role: Role) {
    sessionStorage.setItem('gulfshore.token', fakeToken(role));
    open.mockClear();
    TestBed.configureTestingModule({
      imports: [Dining],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Dining);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('kitchen staff see new and preparing orders, start one and deliver another', async () => {
    const fixture = await render('FNB_STAFF');
    http.expectOne('/api/v1/dining/orders/open').flush([order(1, 'PLACED', '412'), order(2, 'PREPARING', '916')]);
    http.expectOne('/api/v1/dining/menu').flush([]);
    http.expectOne('/api/v1/dining/in-house').flush([]);
    http.expectOne((r) => r.url === '/api/v1/dining/tables').flush([]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('[data-column=New] .room')!.textContent).toContain('412');
    expect(el.querySelector('[data-column=Preparing] .room')!.textContent).toContain('916');

    (el.querySelector('[data-order="1"] .start') as HTMLButtonElement).click();
    const start = http.expectOne('/api/v1/dining/orders/1/status');
    expect(start.request.body).toEqual({ status: 'PREPARING' });
    start.flush(order(1, 'PREPARING', '412'));
    await fixture.whenStable();
    expect(el.querySelectorAll('[data-column=Preparing] .order').length).toBe(2);

    // how it's paid is settled in the dialog, which does the delivering
    delivered = order(2, 'DELIVERED', '916', { settlement: 'CARD', paymentRef: 'MOCK-1' });
    (el.querySelector('[data-order="2"] .deliver') as HTMLButtonElement).click();
    expect(open).toHaveBeenCalledWith(DeliverDialog, expect.objectContaining({ data: expect.objectContaining({ id: 2 }) }));
    await fixture.whenStable();
    expect(el.querySelector('[data-order="2"]')).toBeNull();
  });

  it('an order stays in the queue when the dialog is closed without delivering', async () => {
    const fixture = await render('FNB_STAFF');
    http.expectOne('/api/v1/dining/orders/open').flush([order(2, 'PREPARING', '916')]);
    http.expectOne('/api/v1/dining/menu').flush([]);
    http.expectOne('/api/v1/dining/in-house').flush([]);
    http.expectOne((r) => r.url === '/api/v1/dining/tables').flush([]);
    await fixture.whenStable();

    delivered = undefined;
    (fixture.nativeElement.querySelector('[data-order="2"] .deliver') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-order="2"]')).not.toBeNull();
  });

  it('a receptionist takes orders but never loads the kitchen queue', async () => {
    const fixture = await render('RECEPTIONIST');
    http.expectNone('/api/v1/dining/orders/open');
    http.expectOne('/api/v1/dining/menu').flush([{ id: 5, name: 'Key Lime Pie', category: 'DESSERT', price: 9 }]);
    http.expectOne('/api/v1/dining/in-house').flush([{ reservationId: 7, roomNumber: '412', guestName: 'Amelia Hart' }]);
    http.expectOne((r) => r.url === '/api/v1/dining/tables').flush([]);
    await fixture.whenStable();

    const dining = fixture.componentInstance as unknown as {
      change(item: { id: number }, delta: number): void; reservationId: number | null; placeOrder(): void;
    };
    dining.change({ id: 5 }, 1);
    dining.change({ id: 5 }, 1);
    dining.reservationId = 7;
    dining.placeOrder();

    const req = http.expectOne('/api/v1/dining/orders');
    expect(req.request.body).toEqual({ reservationId: 7, lines: [{ menuItemId: 5, quantity: 2 }], notes: null });
    req.flush(order(9, 'PLACED', '412'));
  });

  it('a concierge only books tables, for the day on screen', async () => {
    const fixture = await render('CONCIERGE');
    http.expectNone('/api/v1/dining/menu');
    const day = http.expectOne((r) => r.url === '/api/v1/dining/tables');
    expect(day.request.params.get('date')).toBe(isoDate(new Date()));
    day.flush([]);

    const dining = fixture.componentInstance as unknown as { tableName: string; tableParty: number; tableTime: string; bookTable(): void };
    dining.tableName = 'Hart, party of 2';
    dining.tableParty = 2;
    dining.tableTime = '19:30';
    dining.bookTable();

    const req = http.expectOne('/api/v1/dining/tables');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ guestName: 'Hart, party of 2', partySize: 2, reservedAt: `${isoDate(new Date())}T19:30:00`, notes: null });
    req.flush({ id: 1, guestName: 'Hart, party of 2', partySize: 2, reservedAt: `${isoDate(new Date())}T19:30:00`, notes: null });
    http.expectOne((r) => r.url === '/api/v1/dining/tables' && r.method === 'GET').flush([]);
  });

  it('the Send to kitchen button works through the real screen: pick a guest, add an item, send', async () => {
    const fixture = await render('RECEPTIONIST');
    http.expectOne('/api/v1/dining/menu').flush([{ id: 5, name: 'Key Lime Pie', category: 'DESSERT', price: 9 }]);
    http.expectOne('/api/v1/dining/in-house').flush([{ reservationId: 7, roomNumber: '412', guestName: 'Amelia Hart' }]);
    http.expectOne((r) => r.url === '/api/v1/dining/tables').flush([]);
    const loader = TestbedHarnessEnvironment.loader(fixture);

    await (await loader.getHarness(MatTabGroupHarness)).selectTab({ label: 'Room service order' });
    const send = await loader.getHarness(MatButtonHarness.with({ text: 'Send to kitchen' }));
    const why = () => fixture.nativeElement.querySelector('[data-testid=order-blocker]')?.textContent;
    expect(await send.isDisabled()).toBe(true);
    expect(why()).toBe("Choose the guest's room at the top first");

    await (await loader.getHarness(MatSelectHarness)).clickOptions({ text: /Amelia Hart/ });
    expect(why()).toBe('Add at least one item');
    await (await loader.getHarness(MatButtonHarness.with({ selector: '[aria-label="Add Key Lime Pie"]' }))).click();
    expect(await send.isDisabled()).toBe(false);
    expect(why()).toBeUndefined();

    await send.click();
    const req = http.expectOne('/api/v1/dining/orders');
    expect(req.request.body).toEqual({ reservationId: 7, lines: [{ menuItemId: 5, quantity: 1 }], notes: null });
    req.flush(order(9, 'PLACED', '412'));
  });
});
