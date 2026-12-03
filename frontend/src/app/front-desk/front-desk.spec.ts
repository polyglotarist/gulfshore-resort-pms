import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { FrontDesk } from './front-desk';
import { KeyCardDialog } from './key-card-dialog';
import { addDays, isoDate } from '../shared/dates';
import { entry } from '../../testing/folios';
import { reservation } from '../../testing/reservations';

describe('FrontDesk', () => {
  let http: HttpTestingController;
  const open = vi.fn();
  const today = isoDate(new Date());

  async function render() {
    open.mockReset();
    TestBed.configureTestingModule({
      imports: [FrontDesk],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open } }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FrontDesk);
    answerBoard();
    await fixture.whenStable();
    return fixture;
  }

  function answerBoard(date = today) {
    const req = http.expectOne((r) => r.url === '/api/v1/front-desk/board');
    expect(req.request.params.get('date')).toBe(date);
    req.flush({
      date,
      arrivals: [entry(1, '101', 'VACANT_CLEAN'), entry(2, '102', 'VACANT_DIRTY')],
      departures: [entry(3, '201', 'OCCUPIED', 'CHECKED_IN', -3)],
      inHouse: [],
    });
  }

  const row = (el: HTMLElement, id: number) => el.querySelector(`[data-id="${id}"]`) as HTMLElement;

  it("shows today's counts per tab", async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect(el.querySelector('[data-tab=arrivals]')!.textContent).toBe('2');
    expect(el.querySelector('[data-tab=departures]')!.textContent).toBe('1');
    expect(el.querySelector('[data-tab=inHouse]')!.textContent).toBe('0');
  });

  it('only lets a guest check in to a clean room', async () => {
    const el: HTMLElement = (await render()).nativeElement;

    expect((row(el, 1).querySelector('button.check-in') as HTMLButtonElement).disabled).toBe(false);
    expect((row(el, 2).querySelector('button.check-in') as HTMLButtonElement).disabled).toBe(true);
  });

  it('checks in, shows the key and reloads the board', async () => {
    const fixture = await render();

    (row(fixture.nativeElement, 1).querySelector('button.check-in') as HTMLButtonElement).click();
    http.expectOne('/api/v1/front-desk/check-in/1').flush({ reservation: reservation({ id: 1, status: 'CHECKED_IN' }), keyCardCode: 'KEY-101-123456' });

    expect(open).toHaveBeenCalledWith(KeyCardDialog, expect.objectContaining({ data: expect.objectContaining({ keyCardCode: 'KEY-101-123456' }) }));
    answerBoard();
  });

  it('reloads the board when check-in is refused', async () => {
    const fixture = await render();

    (row(fixture.nativeElement, 1).querySelector('button.check-in') as HTMLButtonElement).click();
    http.expectOne('/api/v1/front-desk/check-in/1').flush({ detail: 'Room 101 is not ready' }, { status: 409, statusText: 'Conflict' });

    expect(open).not.toHaveBeenCalled();
    answerBoard();
  });

  it('looks at another day without check-in', async () => {
    const fixture = await render();
    const desk = fixture.componentInstance as unknown as { shift: (n: number) => void };

    desk.shift(1);
    answerBoard(isoDate(addDays(new Date(), 1)));
    await fixture.whenStable();

    expect((row(fixture.nativeElement, 1).querySelector('button.check-in') as HTMLButtonElement).disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('.page-subtitle').textContent).toContain('viewing only');
  });
});
