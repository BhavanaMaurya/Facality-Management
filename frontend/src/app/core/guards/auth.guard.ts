import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Permission } from '../models/auth.model';
import { AuthService } from '../services/auth.service';

/** Requires a logged-in user. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() ? true : inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

/** Keeps logged-in users away from the login page. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (!auth.isLoggedIn()) {
    return true;
  }
  return inject(Router).createUrlTree([auth.mustChangePassword() ? '/change-password' : '/dashboard']);
};

/** Sends users still on a default password to the change-password page. */
export const passwordChangedGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.mustChangePassword() ? inject(Router).createUrlTree(['/change-password']) : true;
};

/** Allows the route when the user's role holds any of the permissions. */
export function permissionGuard(...permissions: Permission[]): CanActivateFn {
  return () => (inject(AuthService).hasAny(...permissions) ? true : inject(Router).createUrlTree(['/dashboard']));
}
