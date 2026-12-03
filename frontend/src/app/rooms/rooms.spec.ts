import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Rooms } from './rooms';
import { Role } from '../core/api/models';
import { TYPES, page, room } from '../../testing/rooms';
import { fakeToken } from '../../testing/tokens';

describe('Rooms', () => {
  let http: HttpTestingController;
  const open = vi.fn();

  async function render(role: Role = 'MANAGER') {
    sessionStorage.setItem('gulfshore.token', fakeToken(role));
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [Rooms],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Rooms);
    http.expectOne((r) => r.url === '/api/v1/rooms').flush(
      page([room('101', 'VACANT_CLEAN'), room('102', 'OCCUPIED'), room('201', 'OUT_OF_ORDER', TYPES[1]), room('202', 'VACANT_DIRTY', TYPES[1])]),
    );
    http.expectOne('/api/v1/room-types').flush(TYPES);
    await fixture.whenStable();
    return fixture;
  }

  const numbers = (el: HTMLElement) => Array.from(el.querySelectorAll('td.number')).map((td) => td.textContent!.trim());

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('lists every room with its status', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(numbers(el)).toEqual(['101', '102', '201', '202']);
    expect(el.querySelector('tr:nth-child(3) .status-pill')!.textContent).toContain('Out of order');
  });

  it('filters by status, by type and by number', async () => {
    const fixture = await render();
    const el: HTMLElement = fixture.nativeElement;
    const component = fixture.componentInstance as unknown as Record<string, { set: (v: string) => void }>;

    component['status'].set('OCCUPIED');
    await fixture.whenStable();
    expect(numbers(el)).toEqual(['102']);

    component['status'].set('ALL');
    component['typeCode'].set('BDQ');
    await fixture.whenStable();
    expect(numbers(el)).toEqual(['201', '202']);

    component['typeCode'].set('ALL');
    component['search'].set('10');
    await fixture.whenStable();
    expect(numbers(el)).toEqual(['101', '102']);

    component['search'].set('999');
    await fixture.whenStable();
    expect(el.querySelector('.empty')!.textContent).toContain('No rooms match');
  });

  it('a manager takes a room out of order and the row updates', async () => {
    const fixture = await render();
    const rooms = fixture.componentInstance as unknown as { setStatus: (r: unknown, s: string) => void };

    rooms.setStatus(room('101', 'VACANT_CLEAN'), 'OUT_OF_ORDER');
    const req = http.expectOne('/api/v1/rooms/101/status');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ status: 'OUT_OF_ORDER' });
    req.flush(room('101', 'OUT_OF_ORDER'));
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('tr:nth-child(1) .status-pill').textContent).toContain('Out of order');
  });

  it('adds the room the dialog created, in number order', async () => {
    const fixture = await render();
    open.mockReturnValue({ afterClosed: () => of(room('110', 'VACANT_CLEAN')) });

    (fixture.nativeElement.querySelector('.heading button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(open.mock.calls[0][1]).toMatchObject({ data: TYPES });
    expect(numbers(fixture.nativeElement)).toEqual(['101', '102', '110', '201', '202']);
  });

  it('a receptionist sees rooms but cannot change them; they can still report a problem', async () => {
    const fixture = await render('RECEPTIONIST');
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('.heading button')).toBeNull();
    expect((fixture.componentInstance as unknown as { canManage: boolean }).canManage).toBe(false);
    expect(el.querySelectorAll('button[aria-label^="Actions for room"]').length).toBe(4);
  });

  it('reporting a problem opens the maintenance dialog for that room, then reloads the rooms', async () => {
    const fixture = await render('HOUSEKEEPER');
    open.mockReturnValue({ afterClosed: () => of({ id: 5, roomNumber: '101' }) });

    (fixture.componentInstance as unknown as { reportProblem: (r: unknown) => void }).reportProblem(room('101', 'VACANT_CLEAN'));

    expect(open.mock.calls[0][1]).toMatchObject({ data: { room: expect.objectContaining({ number: '101' }) } });
    http.expectOne((r) => r.url === '/api/v1/rooms').flush(page([room('101', 'OUT_OF_ORDER')]));
  });
});
