import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { Shell } from './shell';
import { fakeToken } from '../../testing/tokens';

describe('Shell', () => {
  async function render(token: string) {
    sessionStorage.setItem('gulfshore.token', token);
    TestBed.configureTestingModule({ imports: [Shell], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(Shell);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => sessionStorage.clear());

  it('shows who is logged in and the menu for their role', async () => {
    const el: HTMLElement = (await render(fakeToken('FNB_STAFF'))).nativeElement;

    expect(el.querySelector('.who')!.textContent).toContain('fnb_staff@gulfshore.test');
    expect(el.querySelector('.who')!.textContent).toContain('F&B staff');
    expect(el.querySelector('mat-nav-list')!.textContent).toContain('Dashboard');
  });

  it('says so on the public demo, and only there', async () => {
    const fixture = await render(fakeToken('MANAGER'));
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('[data-testid=demo-banner]')).toBeNull();

    const inFiveHours = new Date(Date.now() + 5 * 3_600_000).toISOString();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/public/demo-info').flush({ demo: true, nextResetAt: inFiveHours });
    await fixture.whenStable();
    expect(el.querySelector('[data-testid=demo-banner]')!.textContent).toContain('Resets in 5 hours');
  });

  it('logs out and returns to the login page', async () => {
    const fixture = await render(fakeToken('MANAGER'));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    (fixture.nativeElement.querySelector('button[aria-label="Log out"]') as HTMLButtonElement).click();

    expect(sessionStorage.getItem('gulfshore.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith('/login');
  });
});
