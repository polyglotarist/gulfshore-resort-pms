import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';
import { SILENT } from './http-context';
import { problemMessage } from './problem';

/** Shows the API's own message (e.g. "Room 412 is not ready") for any failed call, unless marked SILENT. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const snackBar = inject(MatSnackBar);
  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401 && !req.context.get(SILENT)) {
        snackBar.open(problemMessage(error), 'Dismiss', { duration: 6000 });
      }
      return throwError(() => error);
    }),
  );
};
