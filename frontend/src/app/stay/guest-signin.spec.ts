import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { GuestSignIn } from './guest-signin';
import { AuthService } from '../core/auth/auth.service';
import { DemoInfoService } from '../core/demo-info';
import { fakeToken } from '../../testing/tokens';

describe('GuestSignIn', () => {
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;

  async function render(returnUrl?: string) {
    sessionStorage.clear();
    TestBed.configureTestingModule({ imports: [GuestSignIn], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(GuestSignIn);
    if (returnUrl) {
      fixture.componentRef.setInput('returnUrl', returnUrl);
    }
    await fixture.whenStable();
    return fixture;
  }

  type Page = {
    register: { setValue: (v: object) => void };
    signIn: { setValue: (v: object) => void };
    submitRegister: () => void;
    submitSignIn: () => void;
  };

  afterEach(() => http.verify());

  it('creates an account and goes back to the booking being made', async () => {
    const back = '/stay/checkout?roomTypeId=1&ratePlan=BEST_AVAILABLE';
    const fixture = await render(back);
    const page = fixture.componentInstance as unknown as Page;

    page.register.setValue({ firstName: 'Amelia', lastName: 'Hart', email: 'amelia@example.com', phone: ' ', password: 'Sunset2026!' });
    page.submitRegister();
    const req = http.expectOne('/api/v1/auth/register');
    expect(req.request.body).toEqual({ firstName: 'Amelia', lastName: 'Hart', email: 'amelia@example.com', phone: null, password: 'Sunset2026!' });
    req.flush({ accessToken: fakeToken('GUEST', 'amelia@example.com'), tokenType: 'Bearer', expiresInSeconds: 3600 });

    expect(navigate).toHaveBeenCalledWith(back);
  });

  it('never returns to a page outside the booking site', async () => {
    const page = (await render('https://evil.example/steal')).componentInstance as unknown as Page;

    page.signIn.setValue({ email: 'amelia@example.com', password: 'Sunset2026!' });
    page.submitSignIn();
    http.expectOne('/api/v1/auth/login').flush({ accessToken: fakeToken('GUEST', 'amelia@example.com'), tokenType: 'Bearer', expiresInSeconds: 3600 });

    expect(navigate).toHaveBeenCalledWith('/stay/trips');
  });

  it('turns a staff login away and leaves nobody signed in', async () => {
    const fixture = await render();
    const page = fixture.componentInstance as unknown as Page;

    page.signIn.setValue({ email: 'receptionist@gulfshore.test', password: 'Admin123!' });
    page.submitSignIn();
    http.expectOne('/api/v1/auth/login').flush({ accessToken: fakeToken('RECEPTIONIST'), tokenType: 'Bearer', expiresInSeconds: 3600 });
    await fixture.whenStable();

    expect(TestBed.inject(AuthService).user()).toBeNull();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('staff login');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('offers the made-up guests on the public demo only', async () => {
    const fixture = await render();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('.demo')).toBeNull();

    TestBed.inject(DemoInfoService).info.set({ demo: true, nextResetAt: null });
    await fixture.whenStable();
    (el.querySelector('.demo button') as HTMLButtonElement).click();
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ email: 'sofia.marchetti@example.com', password: 'Guest123!' });
    req.flush({ accessToken: fakeToken('GUEST', 'sofia.marchetti@example.com'), tokenType: 'Bearer', expiresInSeconds: 3600 });
    expect(navigate).toHaveBeenCalledWith('/stay/trips');
  });

  it('explains a refused sign-up and a wrong password', async () => {
    const fixture = await render();
    const page = fixture.componentInstance as unknown as Page;

    page.register.setValue({ firstName: 'A', lastName: 'B', email: 'amelia.hart@example.com', phone: '', password: 'Sunset2026!' });
    page.submitRegister();
    http.expectOne('/api/v1/auth/register').flush({ detail: 'This email already has an account or a booking with us.' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('already has an account');

    page.signIn.setValue({ email: 'amelia.hart@example.com', password: 'wrong-pass' });
    page.submitSignIn();
    http.expectOne('/api/v1/auth/login').flush({ detail: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Wrong email or password');
  });
});
