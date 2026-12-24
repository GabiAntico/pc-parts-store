import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, Observable, of, tap, throwError } from 'rxjs';
import { ADMIN_URL, Session, SESSION_URL } from './admin-api';

export const SIGN_IN_PATH = '/admin/sign-in';

/** What the backend says about the session; `unknown` when it could not be asked. */
export type SessionState = 'signed_in' | 'signed_out' | 'unknown';

/**
 * Who is signed in to the back office. The session itself is a cookie the page cannot read (D-022); this only
 * remembers the name the backend answered. Asking also brings the XSRF-TOKEN cookie, which Angular sends back in
 * the X-XSRF-TOKEN header of every change.
 */
@Injectable({ providedIn: 'root' })
export class AdminSession {
  private readonly http = inject(HttpClient);
  private readonly name = signal<string | undefined>(undefined);

  readonly username = this.name.asReadonly();

  check(): Observable<SessionState> {
    return this.http.get<Session>(SESSION_URL).pipe(
      tap((session) => this.name.set(session.username)),
      map((): SessionState => 'signed_in'),
      catchError((error: HttpErrorResponse) => {
        this.forget();
        return of<SessionState>(error.status === 401 ? 'signed_out' : 'unknown');
      }),
    );
  }

  signIn(username: string, password: string): Observable<Session> {
    return this.http
      .post<Session>(SESSION_URL, { username, password })
      .pipe(tap((session) => this.name.set(session.username)));
  }

  signOut(): Observable<void> {
    return this.http.delete<void>(SESSION_URL).pipe(tap(() => this.forget()));
  }

  forget(): void {
    this.name.set(undefined);
  }
}

/** Opens a page of the back office for the signed-in admin; anyone else signs in first, then comes back to it. */
export const whenSignedIn: CanActivateFn = (_route, state) => {
  const session = inject(AdminSession);
  const router = inject(Router);
  if (session.username()) {
    return true;
  }
  return session.check().pipe(
    map((found) =>
      // When the backend cannot be asked, the page opens and says so itself.
      found === 'signed_out'
        ? router.createUrlTree([SIGN_IN_PATH], { queryParams: { returnUrl: state.url } })
        : true,
    ),
  );
};

/** Opens the sign-in page, unless the admin is signed in already. */
export const whenSignedOut: CanActivateFn = () => {
  const session = inject(AdminSession);
  const router = inject(Router);
  return session
    .check()
    .pipe(map((found) => (found === 'signed_in' ? router.createUrlTree(['/admin/orders']) : true)));
};

/** A session that ended while a page was open: its next request is a 401, and the admin signs in again. */
export const signInAgain: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(`${ADMIN_URL}/`) || request.url === SESSION_URL) {
    return next(request);
  }
  const session = inject(AdminSession);
  const router = inject(Router);
  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        session.forget();
        if (!router.url.startsWith(SIGN_IN_PATH)) {
          void router.navigate([SIGN_IN_PATH], { queryParams: { returnUrl: router.url } });
        }
      }
      return throwError(() => error);
    }),
  );
};
