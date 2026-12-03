import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService, decodeToken } from './auth.service';
import { fakeToken } from '../../../testing/tokens';

describe('decodeToken', () => {
  it('reads email, role and expiry from the JWT', () => {
    const user = decodeToken(fakeToken('RECEPTIONIST'));

    expect(user?.email).toBe('receptionist@gulfshore.test');
    expect(user?.role).toBe('RECEPTIONIST');
    expect(user!.expiresAt).toBeGreaterThan(Date.now());
  });

  it('returns null for garbage', () => {
    expect(decodeToken('not-a-jwt')).toBeNull();
  });
});

describe('AuthService', () => {
  let http: HttpTestingController;

  function create(): AuthService {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthService);
  }

  beforeEach(() => sessionStorage.clear());
  afterEach(() => http.verify());

  it('logs in, stores the token and exposes the user', () => {
    const auth = create();
    let email = '';

    auth.login('manager@gulfshore.test', 'Admin123!').subscribe((user) => (email = user.email));
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ email: 'manager@gulfshore.test', password: 'Admin123!' });
    req.flush({ accessToken: fakeToken('MANAGER'), tokenType: 'Bearer', expiresInSeconds: 7200 });

    expect(email).toBe('manager@gulfshore.test');
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.hasAnyRole(['ADMIN', 'MANAGER'])).toBe(true);
    expect(auth.hasAnyRole(['HOUSEKEEPER'])).toBe(false);
    expect(sessionStorage.getItem('gulfshore.token')).toBe(auth.accessToken());
  });

  it('restores the login from sessionStorage after a page reload', () => {
    sessionStorage.setItem('gulfshore.token', fakeToken('HOUSEKEEPER'));

    expect(create().user()?.role).toBe('HOUSEKEEPER');
  });

  it('treats an expired token as logged out', () => {
    sessionStorage.setItem('gulfshore.token', fakeToken('MANAGER', 'manager@gulfshore.test', -60));

    expect(create().isAuthenticated()).toBe(false);
  });

  it('logout forgets the token', () => {
    sessionStorage.setItem('gulfshore.token', fakeToken('MANAGER'));
    const auth = create();

    auth.logout();

    expect(auth.user()).toBeNull();
    expect(sessionStorage.getItem('gulfshore.token')).toBeNull();
  });
});
