import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Availability } from './availability';
import { addDays, isoDate } from '../shared/dates';
import { TYPES, room } from '../../testing/rooms';

describe('Availability', () => {
  let http: HttpTestingController;

  async function render() {
    TestBed.configureTestingModule({ imports: [Availability], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Availability);
    await fixture.whenStable();
    return fixture;
  }

  const card = (el: HTMLElement, code: string) => el.querySelector(`[data-type=${code}]`)!.textContent!;

  it('searches tonight for 2 guests on open, one call per room type', async () => {
    const fixture = await render();
    const today = isoDate(new Date());
    const tomorrow = isoDate(addDays(new Date(), 1));

    http.expectOne('/api/v1/room-types').flush(TYPES);
    const calls = http.match((r) => r.url === '/api/v1/reservations/availability');
    expect(calls.map((c) => c.request.params.get('roomTypeId'))).toEqual(['1', '2', '4']);
    expect(calls[0].request.params.get('checkIn')).toBe(today);
    expect(calls[0].request.params.get('checkOut')).toBe(tomorrow);
    calls[0].flush([room('101', 'VACANT_CLEAN'), room('102', 'VACANT_CLEAN')]);
    calls[1].flush([]);
    calls[2].flush([room('1501', 'VACANT_CLEAN', TYPES[2])]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('.summary')!.textContent).toContain('3 rooms free for 2 guests');
    expect(card(el, 'GVK')).toContain('Rooms 101, 102');
    expect(card(el, 'GVK')).toContain('$389.00');
    expect(card(el, 'BDQ')).toContain('Sold out');
  });

  it('skips types too small for the party and prices the whole stay', async () => {
    const fixture = await render();
    http.expectOne('/api/v1/room-types').flush(TYPES);
    http.match(() => true).forEach((r) => r.flush([]));
    const component = fixture.componentInstance as unknown as Record<string, { set: (v: unknown) => void }> & { search: () => void };

    const checkIn = addDays(new Date(), 10);
    component['checkIn'].set(checkIn);
    component['checkOut'].set(addDays(checkIn, 3));
    component['guests'].set(4);
    component.search();
    http.expectOne('/api/v1/room-types').flush(TYPES);
    const calls = http.match((r) => r.url === '/api/v1/reservations/availability');
    // the Gulf View King sleeps 2, so it isn't searched
    expect(calls.map((c) => c.request.params.get('roomTypeId'))).toEqual(['2', '4']);
    calls[0].flush([room('301', 'VACANT_CLEAN', TYPES[1])]);
    calls[1].flush([]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(card(el, 'GVK')).toContain('Too small for 4 guests');
    expect(card(el, 'BDQ')).toContain('$1,287.00');
    expect(card(el, 'BDQ')).toContain('3 nights');
  });

  it('will not search without at least one night', async () => {
    const fixture = await render();
    http.expectOne('/api/v1/room-types').flush(TYPES);
    http.match(() => true).forEach((r) => r.flush([]));
    const component = fixture.componentInstance as unknown as Record<string, { set: (v: unknown) => void }> & { search: () => void };

    component['checkOut'].set(new Date());
    component.search();

    http.expectNone('/api/v1/room-types');
  });
});
