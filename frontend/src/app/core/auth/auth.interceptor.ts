import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Adds the bearer token to API calls; on 401 the session is over, so go back to the login page. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const isLogin = req.url.startsWith('/api/v1/auth/');
  const token = auth.accessToken();

  const request =
    token && req.url.startsWith('/api/') && !isLogin
      ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : req;

  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !isLogin) {
        auth.logout();
        // guests go back to the booking site's sign-in, staff to the staff login
        const signIn = router.url.startsWith('/stay') ? '/stay/signin' : '/login';
        router.navigate([signIn], { queryParams: { reason: 'expired', returnUrl: router.url } });
      }
      return throwError(() => error);
    }),
  );
};
