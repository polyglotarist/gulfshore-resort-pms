import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Dashboard } from './dashboard';
import { Role, Room, RoomStatus } from '../core/api/models';
import { fakeToken } from '../../testing/tokens';
import { reservation } from '../../testing/reservations';

function room(number: string, status: RoomStatus): Room {
  return { id: Number(number), number, floor: Number(number[0]), viewType: 'GULF', status, roomTypeCode: 'GVK', roomTypeName: 'Gulf View King' };
}

describe('Dashboard', () => {
  let http: HttpTestingController;

  async function render(role: Role = 'MANAGER') {
    sessionStorage.setItem('gulfshore.token', fakeToken(role, 'marisol.reyes@gulfshore.test'));
    TestBed.configureTestingModule({ imports: [Dashboard], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Dashboard);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => sessionStorage.clear());

  it('counts rooms by status, works out occupancy and draws floors top-down', async () => {
    const fixture = await render();
    const req = http.expectOne((r) => r.url === '/api/v1/rooms');
    expect(req.request.params.get('size')).toBe('500');

    req.flush({
      content: [
        room('101', 'OCCUPIED'), room('102', 'VACANT_CLEAN'), room('103', 'VACANT_DIRTY'),
        room('201', 'OCCUPIED'), room('202', 'OUT_OF_ORDER'),
      ],
      page: { size: 500, number: 0, totalElements: 5, totalPages: 1 },
    });
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('h1')!.textContent).toContain('Marisol');
    expect(el.querySelector('[data-status=OCCUPIED] .value')!.textContent!.trim()).toBe('2');
    expect(el.querySelector('[data-status=OUT_OF_ORDER] .value')!.textContent!.trim()).toBe('1');
    // 2 occupied of 4 sellable (the out-of-order room doesn't count)
    expect(el.querySelector('.occupancy .value')!.textContent!.trim()).toBe('50%');
    const floors = Array.from(el.querySelectorAll('.floor-label')).map((f) => f.textContent!.trim());
    expect(floors).toEqual(['Floor 2', 'Floor 1']);
    expect(el.querySelector('.room[aria-label="Room 202, Out of order"]')!.classList).toContain('ooo');
  });

  it('says so when the rooms cannot be loaded', async () => {
    const fixture = await render();

    http.expectOne((r) => r.url === '/api/v1/rooms').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain("Couldn't load the rooms");
  });

  it("shows front-office roles today's arrivals, departures and guests in house", async () => {
    const fixture = await render('RECEPTIONIST');
    const entry = (id: number) => ({ reservation: reservation({ id }), roomStatus: 'OCCUPIED' as RoomStatus });
    http.expectOne((r) => r.url === '/api/v1/rooms').flush({ content: [], page: { size: 500, number: 0, totalElements: 0, totalPages: 0 } });
    http.expectOne('/api/v1/front-desk/board').flush({ date: '2026-12-07', arrivals: [entry(1)], departures: [entry(2), entry(3)], inHouse: [entry(4), entry(5), entry(6)] });
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    const card = (key: string) => [el.querySelector(`[data-today=${key}] .value`)!.textContent, el.querySelector(`[data-today=${key}] .label`)!.textContent!.trim()];
    expect(card('arrivals')).toEqual(['1', 'arrival still to check in']);
    expect(card('departures')).toEqual(['2', 'departures due out']);
    expect(card('in-house')).toEqual(['3', 'staying tonight']);
    expect(el.querySelector('[data-today=arrivals]')!.getAttribute('href')).toBe('/front-desk');
  });

  it("doesn't ask housekeepers' dashboards for the front-desk board", async () => {
    const fixture = await render('HOUSEKEEPER');
    http.expectOne((r) => r.url === '/api/v1/rooms').flush({ content: [], page: { size: 500, number: 0, totalElements: 0, totalPages: 0 } });
    await fixture.whenStable();

    http.expectNone('/api/v1/front-desk/board');
    expect(fixture.nativeElement.querySelector('.today')).toBeNull();
  });
});
