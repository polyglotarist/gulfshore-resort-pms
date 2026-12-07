import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from '../api/models';
import { AuthService } from './auth.service';
import { STAFF } from './roles';

/** The staff area: a valid login by a staff role, otherwise the login page. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    auth.logout();
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }
  if (!auth.hasAnyRole(STAFF)) {
    auth.logout();
    return router.createUrlTree(['/login'], { queryParams: { reason: 'staff-only' } });
  }
  return true;
};

/** The booking site's own pages (checkout, my trips): a signed-in guest, otherwise the guest sign-in. */
export const guestGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.isAuthenticated() && auth.hasAnyRole(['GUEST'])) {
    return true;
  }
  return inject(Router).createUrlTree(['/stay/signin'], { queryParams: { returnUrl: state.url } });
};

/** A screen for some roles only (route data `roles`); others go back to the dashboard. */
export const roleGuard: CanActivateFn = (route) => {
  const roles = route.data['roles'] as readonly Role[] | undefined;
  return !roles || inject(AuthService).hasAnyRole(roles) ? true : inject(Router).createUrlTree(['/']);
};
