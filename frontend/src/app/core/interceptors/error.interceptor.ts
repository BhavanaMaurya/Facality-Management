import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const toast = inject(ToastService);

  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && !req.url.endsWith('/auth/login')) {
        if (error.status === 401 && auth.token()) {
          toast.info('Your session has expired. Please log in again.');
          auth.logout();
        } else if (error.status === 403 && error.error?.code === 'PASSWORD_CHANGE_REQUIRED') {
          auth.markPasswordChangeRequired();
          router.navigate(['/change-password']);
        }
      }
      return throwError(() => error);
    }),
  );
};
