import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { Booking } from './booking';
import { addDays, isoDate } from '../shared/dates';
import { TYPES, room } from '../../testing/rooms';
import { guest, reservation } from '../../testing/reservations';

type BookingApi = {
  adultCount: { set: (n: number) => void };
  stayChanged: () => void;
  typeId: { set: (n: number) => void; (): number | null };
  plan: { set: (p: string) => void };
  canBook: () => boolean;
  roomTotal: () => number;
  book: () => void;
};

describe('Booking', () => {
  let http: HttpTestingController;
  const arrive = addDays(new Date(), 5);
  const depart = addDays(arrive, 3);

  async function render(inputs: Record<string, string> = {}) {
    TestBed.configureTestingModule({ imports: [Booking], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Booking);
    for (const [key, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(key, value);
    }
    await fixture.whenStable();
    return fixture;
  }

  /** Answers the room-types call and one availability call per type that fits. */
  function answerAvailability(free: Record<number, number>) {
    http.match('/api/v1/room-types').forEach((r) => r.flush(TYPES));
    for (const req of http.match((r) => r.url === '/api/v1/reservations/availability')) {
      const typeId = Number(req.request.params.get('roomTypeId'));
      req.flush(Array.from({ length: free[typeId] ?? 0 }, (_, i) => room(String(101 + i), 'VACANT_CLEAN')));
    }
  }

  async function prefilled(): Promise<ComponentFixture<Booking>> {
    const fixture = await render({ guestId: '7', roomTypeId: '1', checkIn: isoDate(arrive), checkOut: isoDate(depart), adults: '2' });
    http.expectOne('/api/v1/guests/7').flush(guest());
    answerAvailability({ 1: 5, 2: 3, 4: 0 });
    await fixture.whenStable();
    return fixture;
  }

  it('pre-fills from the query string and books with the chosen rate', async () => {
    const fixture = await prefilled();
    const booking = fixture.componentInstance as unknown as BookingApi;
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('.chosen')!.textContent).toContain('Amelia Hart');
    expect(el.querySelector('[data-type=PHS]')!.textContent).toContain('Sold out');
    expect(el.querySelector('[data-type=GVK]')!.textContent).toContain('5 free');

    booking.plan.set('BREAKFAST_INCLUDED');
    await fixture.whenStable();
    // 389 × 1.15 = 447.35 a night, 3 nights
    expect(booking.roomTotal()).toBeCloseTo(1342.05, 2);
    expect(el.querySelector('.total')!.textContent).toContain('$1,342.05');

    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    booking.book();
    const req = http.expectOne((r) => r.method === 'POST' && r.url === '/api/v1/reservations');
    expect(req.request.body).toEqual({
      guestId: 7, roomTypeId: 1, checkIn: isoDate(arrive), checkOut: isoDate(depart), adults: 2, children: 0, ratePlan: 'BREAKFAST_INCLUDED',
    });
    req.flush(reservation({ id: 55 }));

    expect(navigate).toHaveBeenCalledWith(['/reservations', 55]);
  });

  it('drops the chosen type when the party no longer fits it', async () => {
    const fixture = await prefilled();
    const booking = fixture.componentInstance as unknown as BookingApi;

    booking.adultCount.set(3);
    booking.stayChanged();
    answerAvailability({ 2: 3, 4: 1 });
    await fixture.whenStable();

    // the Gulf View King sleeps 2: not searched, and no longer selected
    expect(fixture.nativeElement.querySelector('[data-type=GVK]').textContent).toContain('Too small for 3');
    expect(booking.typeId()).toBeNull();
    expect(booking.canBook()).toBe(false);
  });

  it('cannot book without a guest', async () => {
    const fixture = await render({ roomTypeId: '1', checkIn: isoDate(arrive), checkOut: isoDate(depart) });
    answerAvailability({ 1: 5 });
    await fixture.whenStable();

    expect((fixture.componentInstance as unknown as BookingApi).canBook()).toBe(false);
    expect((fixture.nativeElement.querySelector('button.book') as HTMLButtonElement).disabled).toBe(true);
  });

  it('refreshes availability when the API says the room was just taken', async () => {
    const fixture = await prefilled();
    const booking = fixture.componentInstance as unknown as BookingApi;

    booking.book();
    http.expectOne((r) => r.method === 'POST').flush({ detail: 'No Gulf View King rooms left' }, { status: 409, statusText: 'Conflict' });

    expect(http.match((r) => r.url === '/api/v1/reservations/availability').length).toBe(3);
  });
});
