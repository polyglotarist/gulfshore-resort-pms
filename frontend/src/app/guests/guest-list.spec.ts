import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { GuestList } from './guest-list';
import { page } from '../../testing/rooms';
import { guest } from '../../testing/reservations';

describe('GuestList', () => {
  let http: HttpTestingController;

  async function render() {
    TestBed.configureTestingModule({ imports: [GuestList], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(GuestList);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => vi.useRealTimers());

  it('lists guests by last name, with VIPs marked', async () => {
    const fixture = await render();
    const req = http.expectOne((r) => r.url === '/api/v1/guests');
    expect(req.request.params.get('sort')).toBe('lastName');
    expect(req.request.params.has('query')).toBe(false);
    req.flush(page([guest(), guest({ id: 8, firstName: 'Ben', lastName: 'Okafor', vip: false })]));
    await fixture.whenStable();

    const names = Array.from(fixture.nativeElement.querySelectorAll('td.name')).map((td) => (td as HTMLElement).textContent!.trim());
    expect(names).toEqual(['Hart, Amelia VIP', 'Okafor, Ben']);
  });

  it('searches once the user stops typing, from the first page', async () => {
    const fixture = await render();
    http.expectOne((r) => r.url === '/api/v1/guests').flush(page([]));
    vi.useFakeTimers();
    const list = fixture.componentInstance as unknown as { onQuery: (q: string) => void };

    list.onQuery('ha');
    list.onQuery('har');
    vi.advanceTimersByTime(300);

    const req = http.expectOne((r) => r.url === '/api/v1/guests');
    expect(req.request.params.get('query')).toBe('har');
    expect(req.request.params.get('page')).toBe('0');
  });

  it('opens a guest when their row is clicked', async () => {
    const fixture = await render();
    http.expectOne((r) => r.url === '/api/v1/guests').flush(page([guest()]));
    await fixture.whenStable();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    (fixture.nativeElement.querySelector('tr.clickable') as HTMLElement).click();

    expect(navigate).toHaveBeenCalledWith(['/guests', 7]);
  });
});
