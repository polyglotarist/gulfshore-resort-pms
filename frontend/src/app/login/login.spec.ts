import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { Login } from './login';
import { AuthService } from '../core/auth/auth.service';
import { fakeToken } from '../../testing/tokens';

describe('Login', () => {
  let http: HttpTestingController;
  let router: Router;

  async function render(queryParams = '') {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await router.navigateByUrl('/' + queryParams);
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    return fixture;
  }

  function fillAndSubmit(el: HTMLElement, email: string, password: string) {
    const [emailInput, passwordInput] = Array.from(el.querySelectorAll('input'));
    emailInput.value = email;
    emailInput.dispatchEvent(new Event('input'));
    passwordInput.value = password;
    passwordInput.dispatchEvent(new Event('input'));
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('logs a receptionist in and goes to the page they asked for', async () => {
    const fixture = await render('?returnUrl=%2Ffront-desk');
    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    fillAndSubmit(fixture.nativeElement, 'receptionist@gulfshore.test', 'Admin123!');
    http.expectOne('/api/v1/auth/login').flush({ accessToken: fakeToken('RECEPTIONIST'), tokenType: 'Bearer', expiresInSeconds: 7200 });

    expect(navigate).toHaveBeenCalledWith('/front-desk');
  });

  it('shows "Wrong email or password" on 401', async () => {
    const fixture = await render();

    fillAndSubmit(fixture.nativeElement, 'manager@gulfshore.test', 'nope');
    http.expectOne('/api/v1/auth/login').flush({ detail: 'Bad credentials' }, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Wrong email or password');
  });

  it('turns a GUEST login away', async () => {
    const fixture = await render();

    fillAndSubmit(fixture.nativeElement, 'guest@gulfshore.test', 'Admin123!');
    http.expectOne('/api/v1/auth/login').flush({ accessToken: fakeToken('GUEST'), tokenType: 'Bearer', expiresInSeconds: 7200 });
    await fixture.whenStable();

    expect(TestBed.inject(AuthService).user()).toBeNull();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('for Gulfshore staff');
  });

  it('does not call the API when the form is invalid', async () => {
    const fixture = await render();

    fillAndSubmit(fixture.nativeElement, 'not-an-email', '');

    http.expectNone('/api/v1/auth/login');
  });

  it('explains why the user was sent back to log in', async () => {
    const fixture = await render('?reason=expired');

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('session has ended');
  });

  it('a demo chip logs in with that role', async () => {
    const fixture = await render();
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const chips = Array.from(fixture.nativeElement.querySelectorAll('mat-chip')) as HTMLElement[];

    chips.find((c) => c.textContent?.includes('Housekeeper'))!.click();

    expect(http.expectOne('/api/v1/auth/login').request.body).toEqual({ email: 'housekeeper@gulfshore.test', password: 'Admin123!' });
  });
});
