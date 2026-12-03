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

/** A screen for some roles only (route data `roles`); others go back to the dashboard. */
export const roleGuard: CanActivateFn = (route) => {
  const roles = route.data['roles'] as readonly Role[] | undefined;
  return !roles || inject(AuthService).hasAnyRole(roles) ? true : inject(Router).createUrlTree(['/']);
};
