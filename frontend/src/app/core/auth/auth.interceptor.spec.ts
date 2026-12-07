import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { fakeToken } from '../../../testing/tokens';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: AuthService;
  let router: Router;

  beforeEach(() => {
    sessionStorage.setItem('gulfshore.token', fakeToken('RECEPTIONIST'));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    backend.verify();
    sessionStorage.clear();
  });

  it('adds the bearer token to API calls', () => {
    http.get('/api/v1/rooms').subscribe();

    expect(backend.expectOne('/api/v1/rooms').request.headers.get('Authorization')).toBe(`Bearer ${auth.accessToken()}`);
  });

  it('does not send the token to the login endpoint or outside the API', () => {
    http.post('/api/v1/auth/login', {}).subscribe();
    http.get('/assets/logo.svg').subscribe();

    expect(backend.expectOne('/api/v1/auth/login').request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('/assets/logo.svg').request.headers.has('Authorization')).toBe(false);
  });

  it('on 401 logs out and goes to the login page', () => {
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    http.get('/api/v1/rooms').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/rooms').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.user()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { reason: 'expired', returnUrl: '/' } });
  });

  it('on 401 on the booking site, sends the guest to the guest sign-in instead', () => {
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    vi.spyOn(router, 'url', 'get').mockReturnValue('/stay/trips');

    http.get('/api/v1/me/reservations').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/me/reservations').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(navigate).toHaveBeenCalledWith(['/stay/signin'], { queryParams: { reason: 'expired', returnUrl: '/stay/trips' } });
  });

  it('a wrong password (401 from login) does not redirect', () => {
    const navigate = vi.spyOn(router, 'navigate');

    http.post('/api/v1/auth/login', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(navigate).not.toHaveBeenCalled();
  });
});
