import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RoomService } from './room-service';
import { MenuItem } from '../core/api/models';
import { order } from '../../testing/orders';
import { reservation } from '../../testing/reservations';

describe('RoomService (guest)', () => {
  let http: HttpTestingController;
  const menu: MenuItem[] = [
    { id: 5, name: 'Key Lime Pie', category: 'DESSERT', price: 14 },
    { id: 6, name: 'Gulf Shrimp Tacos', category: 'MAIN', price: 22 },
  ];

  async function render() {
    TestBed.configureTestingModule({ imports: [RoomService], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(RoomService);
    await fixture.whenStable();
    return fixture;
  }

  /** Checked in to stay 7, room 412, with these orders on file (one from an earlier stay). */
  async function inHouse(orders = [order(3, 'PREPARING', '412', { reservationId: 7 }), order(1, 'DELIVERED', '208', { reservationId: 2 })]) {
    const fixture = await render();
    http.expectOne('/api/v1/me/stay').flush(reservation({ id: 7, roomNumber: '412', status: 'CHECKED_IN' }, 0));
    http.expectOne('/api/v1/dining/menu').flush(menu);
    http.expectOne('/api/v1/me/orders').flush(orders);
    await fixture.whenStable();
    return fixture;
  }

  const click = (el: HTMLElement, selector: string) => (el.querySelector(selector) as HTMLButtonElement).click();

  afterEach(() => http.verify());

  it("before check-in it says room service isn't open yet", async () => {
    const fixture = await render();
    http.expectOne('/api/v1/me/stay').flush({ detail: "You're not checked in" }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[data-testid=not-in-house]').textContent).toContain("opens once you've checked in");
    http.expectNone('/api/v1/dining/menu');
  });

  it('adds up the basket with tax and sends it to the kitchen', async () => {
    const fixture = await inHouse([]);
    const el: HTMLElement = fixture.nativeElement;
    expect(el.textContent).toContain('Delivered to room 412');
    expect((el.querySelector('.place') as HTMLButtonElement).disabled).toBe(true);

    click(el, '[data-item="5"] .add');
    click(el, '[data-item="5"] .add');
    await fixture.whenStable();
    // 28.00 + 3.22
    expect(el.querySelector('[data-basket-total]')!.textContent).toContain('$31.22');

    click(el, '.place');
    const req = http.expectOne('/api/v1/me/orders');
    expect(req.request.body).toEqual({ lines: [{ menuItemId: 5, quantity: 2 }], notes: null });
    req.flush(order(11, 'PLACED', '412', { reservationId: 7 }));
    await fixture.whenStable();

    expect(el.querySelector('[data-order="11"] .status-pill')!.textContent).toContain('Sent to the kitchen');
    expect((el.querySelector('.place') as HTMLButtonElement).disabled).toBe(true);
  });

  it("follows this stay's orders and links a delivered one to its receipt", async () => {
    const fixture = await inHouse([
      order(4, 'DELIVERED', '412', { reservationId: 7, settlement: 'CARD' }),
      order(3, 'PREPARING', '412', { reservationId: 7 }),
      order(1, 'DELIVERED', '208', { reservationId: 2 }),
    ]);
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('[data-order="1"]')).toBeNull();
    expect(el.querySelectorAll('[data-order="3"] .track li.done').length).toBe(2);
    expect(el.querySelector('[data-order="3"] .receipt')).toBeNull();
    expect(el.querySelector('[data-order="4"]')!.textContent).toContain('Paid by card');
    expect(el.querySelector('[data-order="4"] .receipt')!.getAttribute('href')).toBe('/stay/receipts/4');
  });
});
