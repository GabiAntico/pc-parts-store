import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Language } from '../../shared/language/language';
import { ADMIN_ORDERS_URL, SESSION_URL } from './admin-api';
import {
  answerSession,
  button,
  configureBackOffice,
  list,
  openAs,
  SIGN_IN_REQUIRED,
  text,
  type,
  UNAUTHORIZED,
} from './admin-testing';

describe('the way in to the back office', () => {
  let http: HttpTestingController;

  beforeEach(() => (http = configureBackOffice()));
  afterEach(() => http.verify());

  const url = () => TestBed.inject(Router).url;
  const orders = () => http.expectOne((request) => request.url === ADMIN_ORDERS_URL);

  function send(page: HTMLElement) {
    type(page, '#username', 'admin');
    type(page, '#password', 'a password for the tests');
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    return http.expectOne({ method: 'POST', url: SESSION_URL });
  }

  it('asks who opens a page to sign in, then takes them to it', async () => {
    const harness = await openAs(http, 'nobody', '/admin/orders?show=paid');
    expect(url()).toBe('/admin/sign-in?returnUrl=%2Fadmin%2Forders%3Fshow%3Dpaid');

    const request = send(harness.routeNativeElement!);
    expect(request.request.body).toEqual({
      username: 'admin',
      password: 'a password for the tests',
    });
    request.flush({ username: 'admin' });
    await vi.waitFor(() => expect(url()).toBe('/admin/orders?show=paid'));
    TestBed.tick();
    orders().flush(list([]));
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement)).toContain('Signed in as admin');
  });

  it('only goes back to a page of the back office', async () => {
    const harness = await openAs(http, 'nobody', '/admin/sign-in?returnUrl=%2F%2Fexample.com');

    send(harness.routeNativeElement!).flush({ username: 'admin' });
    await vi.waitFor(() => expect(url()).toBe('/admin/orders'));
    TestBed.tick();
    orders().flush(list([]));
  });

  it('takes the admin who is signed in already to the orders', async () => {
    await openAs(http, 'admin', '/admin/sign-in');

    expect(url()).toBe('/admin/orders');
    orders().flush(list([]));
  });

  it.each([
    [401, 'admin.invalid_credentials', {}, 'Wrong username or password.'],
    [
      429,
      'admin.too_many_attempts',
      { 'Retry-After': '181' },
      'Too many failed attempts. Try again in 4 minutes.',
    ],
    [
      503,
      'admin.not_configured',
      {},
      'The back office is off: the store has no admin password set.',
    ],
    [502, 'bad gateway', {}, 'The store could not be reached. Try again in a moment.'],
  ])('explains a sign-in answered with %i %s', async (status, code, headers, message) => {
    const harness = await openAs(http, 'nobody', '/admin/sign-in');
    const page = harness.routeNativeElement!;

    send(page).flush({ code }, { status, statusText: 'No', headers });
    await harness.fixture.whenStable();

    expect(text(page.querySelector('[role="alert"]'))).toBe(message);
    expect(page.querySelector<HTMLInputElement>('#password')!.value).toBe('');
    expect(page.querySelector<HTMLInputElement>('#username')!.value).toBe('admin');
  });

  it('asks to sign in again when the session ends while a page is open', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders?page=2');

    orders().flush(SIGN_IN_REQUIRED, UNAUTHORIZED);
    await answerSession(http, 'nobody');

    await vi.waitFor(() =>
      expect(url()).toBe('/admin/sign-in?returnUrl=%2Fadmin%2Forders%3Fpage%3D2'),
    );
    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe('Back office');
  });

  it('signs out', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders');
    orders().flush(list([]));
    await harness.fixture.whenStable();

    button(harness.routeNativeElement!, 'Sign out').click();
    http.expectOne({ method: 'DELETE', url: SESSION_URL }).flush(null);
    await answerSession(http, 'nobody');

    await vi.waitFor(() => expect(url()).toBe('/admin/sign-in'));
  });

  it('says so when the sign-out did not get there', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders');
    orders().flush(list([]));
    await harness.fixture.whenStable();

    button(harness.routeNativeElement!, 'Sign out').click();
    http
      .expectOne({ method: 'DELETE', url: SESSION_URL })
      .flush(null, { status: 502, statusText: 'Bad Gateway' });
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('[role="alert"]'))).toContain(
      'You are still signed in',
    );
  });

  it('explains a failure in the language of the moment', async () => {
    const harness = await openAs(http, 'nobody', '/admin/sign-in');
    const page = harness.routeNativeElement!;
    send(page).flush(
      { code: 'admin.too_many_attempts' },
      { status: 429, statusText: 'No', headers: { 'Retry-After': '30' } },
    );
    await harness.fixture.whenStable();
    expect(text(page.querySelector('[role="alert"]'))).toContain('Try again in 1 minute.');

    TestBed.inject(Language).current.set('es');
    await harness.fixture.whenStable();

    expect(text(page.querySelector('[role="alert"]'))).toBe(
      'Demasiados intentos fallidos. Probá de nuevo en 1 minuto.',
    );
    expect(text(page.querySelector('button[type="submit"]'))).toBe('Ingresar');
  });
});
