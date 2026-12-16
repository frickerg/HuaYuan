import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { Notifier } from './notifier';

/** Turns failed API calls into a readable message, then lets the caller handle the error too. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const notifier = inject(Notifier);
  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 0 || error.status === 502 || error.status === 504) {
        notifier.error("Can't reach the HuaYuan server. Is it running?");
      } else if (error.status >= 500) {
        notifier.error('Something went wrong on the server. Your progress is safe: try again.');
      } else if (error.status !== 404 && error.status !== 403) {
        notifier.error(error.error?.detail ?? `Request failed (${error.status}).`);
      }
      return throwError(() => error);
    }),
  );
};
