import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { authGuard, roleGuard } from './auth.guard';
import { Role } from '../api/models';
import { fakeToken } from '../../../testing/tokens';

describe('guards', () => {
  const state = { url: '/housekeeping' } as RouterStateSnapshot;

  function setUp(token?: string): Router {
    sessionStorage.clear();
    if (token) {
      sessionStorage.setItem('gulfshore.token', token);
    }
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] });
    return TestBed.inject(Router);
  }

  function run(guard: typeof authGuard, data: Record<string, unknown> = {}) {
    const route = { data } as unknown as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => guard(route, state));
  }

  it('sends an anonymous visitor to the login page, remembering where they were going', () => {
    const router = setUp();

    const result = run(authGuard) as UrlTree;

    expect(router.serializeUrl(result)).toBe('/login?returnUrl=%2Fhousekeeping');
  });

  it('sends an expired login to the login page', () => {
    const router = setUp(fakeToken('MANAGER', 'manager@gulfshore.test', -1));

    expect(router.serializeUrl(run(authGuard) as UrlTree)).toContain('/login');
  });

  it('refuses a GUEST login: there are no guest screens', () => {
    const router = setUp(fakeToken('GUEST'));

    expect(router.serializeUrl(run(authGuard) as UrlTree)).toBe('/login?reason=staff-only');
  });

  it('lets staff in', () => {
    setUp(fakeToken('HOUSEKEEPER'));

    expect(run(authGuard)).toBe(true);
  });

  it('roleGuard sends a role that may not see the screen back to the dashboard', () => {
    const router = setUp(fakeToken('HOUSEKEEPER'));
    const roles: Role[] = ['ADMIN', 'MANAGER'];

    expect(router.serializeUrl(run(roleGuard, { roles }) as UrlTree)).toBe('/');
    expect(run(roleGuard)).toBe(true);
  });
});
