import { MatDateRangeInputHarness } from '@angular/material/datepicker/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { StaySearchPage } from './stay-search';
import { addDays, isoDate } from '../shared/dates';
import { stayOption } from '../../testing/stays';

describe('StaySearchPage', () => {
  let http: HttpTestingController;
  const checkIn = isoDate(addDays(new Date(), 20));
  const checkOut = isoDate(addDays(new Date(), 23));

  async function render(query: Record<string, string> = { checkIn, checkOut, adults: '3', children: '1' }) {
    TestBed.configureTestingModule({
      imports: [StaySearchPage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(StaySearchPage);
    for (const [key, value] of Object.entries(query)) {
      fixture.componentRef.setInput(key, value);
    }
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => http.verify());

  it('searches what the link says and shows each room type with pictures, prices and rooms left', async () => {
    const fixture = await render();
    const req = http.expectOne((r) => r.url === '/api/v1/public/stays');
    expect(req.request.params.get('checkIn')).toBe(checkIn);
    expect(req.request.params.get('adults')).toBe('3');
    expect(req.request.params.get('children')).toBe('1');
    req.flush([
      stayOption({ code: 'BDQ', name: 'Beachfront Double', roomTypeId: 2, maxOccupancy: 4, roomsLeft: 2 }),
      stayOption({ code: 'PHS', name: 'Penthouse Suite', roomTypeId: 4, maxOccupancy: 6, roomsLeft: 0 }),
    ]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    const bdq = el.querySelector('[data-room-type=BDQ]')!;
    expect(bdq.querySelector('img')!.getAttribute('src')).toBe('/img/rooms/bdq-1.svg');
    expect(bdq.querySelectorAll('.thumbs button').length).toBe(3);
    expect(bdq.querySelector('.badge')!.textContent).toContain('Only 2 left');
    expect(bdq.querySelector('[data-plan=BEST_AVAILABLE] .nightly')!.textContent).toContain('$389.00');
    expect(bdq.querySelector('[data-plan=BEST_AVAILABLE] .total')!.textContent).toContain('$1,301.21 total incl. tax');
    const book = bdq.querySelector('[data-plan=NON_REFUNDABLE] a')!.getAttribute('href')!;
    expect(book).toContain('/stay/checkout?');
    expect(book).toContain('roomTypeId=2');
    expect(book).toContain('ratePlan=NON_REFUNDABLE');
    expect(book).toContain(`checkIn=${checkIn}`);

    const phs = el.querySelector('[data-room-type=PHS]')!;
    expect(phs.querySelector('.badge')!.textContent).toContain('Sold out');
    expect(phs.querySelector('[data-plan=BEST_AVAILABLE] a')!.getAttribute('aria-disabled')).toBe('true');
  });

  it('searching puts the new dates in the link; impossible dates are explained instead', async () => {
    const fixture = await render();
    http.expectOne((r) => r.url === '/api/v1/public/stays').flush([]);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const page = fixture.componentInstance as unknown as { update: (k: string, v: unknown) => void; search: () => void };

    page.update('checkOut', checkIn);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[data-testid=form-problem]').textContent).toContain('Check-out must be after check-in');
    page.search();
    expect(navigate).not.toHaveBeenCalled();

    const later = isoDate(addDays(new Date(), 40));
    page.update('checkIn', later);
    page.search();
    expect(navigate).toHaveBeenCalledWith(['/stay'], {
      queryParams: { checkIn: later, checkOut: isoDate(addDays(new Date(), 41)), adults: 3, children: 1 },
    });
  });

  it('with no link, searches a week from today for three nights for two adults', async () => {
    await render({});
    const req = http.expectOne((r) => r.url === '/api/v1/public/stays');
    expect(req.request.params.get('checkIn')).toBe(isoDate(addDays(new Date(), 7)));
    expect(req.request.params.get('checkOut')).toBe(isoDate(addDays(new Date(), 10)));
    expect(req.request.params.get('adults')).toBe('2');
    req.flush([]);
  });

  it('dates come from one calendar: check-in, then check-out, with the nights counted', async () => {
    const fixture = await render();
    http.expectOne((r) => r.url === '/api/v1/public/stays').flush([]);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const range = await TestbedHarnessEnvironment.loader(fixture).getHarness(MatDateRangeInputHarness);
    const el: HTMLElement = fixture.nativeElement;
    const typed = (d: Date) => `${d.getMonth() + 1}/${d.getDate()}/${d.getFullYear()}`;

    expect(el.querySelector('[data-testid=form-nights]')!.textContent).toContain('3 nights');

    // a new check-in starts over: check-out is asked for again
    await (await range.getStartInput()).setValue(typed(addDays(new Date(), 30)));
    await fixture.whenStable();
    expect(el.querySelector('[data-testid=form-nights]')).toBeNull();
    expect(el.querySelector('[data-testid=form-problem]')!.textContent).toContain('Choose your dates');

    await (await range.getEndInput()).setValue(typed(addDays(new Date(), 31)));
    await fixture.whenStable();
    expect(el.querySelector('[data-testid=form-nights]')!.textContent).toContain('1 night');
    expect(el.querySelector('[data-testid=form-nights]')!.textContent).not.toContain('nights');

    (fixture.componentInstance as unknown as { search: () => void }).search();
    expect(navigate).toHaveBeenCalledWith(['/stay'], {
      queryParams: { checkIn: isoDate(addDays(new Date(), 30)), checkOut: isoDate(addDays(new Date(), 31)), adults: 3, children: 1 },
    });
  });

  it('the calendar greys out days before today', async () => {
    const fixture = await render();
    http.expectOne((r) => r.url === '/api/v1/public/stays').flush([]);
    const range = await TestbedHarnessEnvironment.loader(fixture).getHarness(MatDateRangeInputHarness);

    expect(await (await range.getStartInput()).getMin()).toBe(isoDate(new Date()));
  });
});
