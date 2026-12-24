import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { StoreTitleStrategy } from '../../shared/store-title-strategy';
import { ORDER_ID, order } from '../checkout/order-testing';
import { AdminOrder, OrderItem, OrderList, SESSION_URL } from './admin-api';
import { signInAgain } from './admin-session';

/** What the back office's tests share: the app's routes over a fake HTTP backend, and bodies the API could send. */

export const UNAUTHORIZED = { status: 401, statusText: 'Unauthorized' };
export const SIGN_IN_REQUIRED = { code: 'admin.sign_in_required' };

export function configureBackOffice(): HttpTestingController {
  TestBed.configureTestingModule({
    providers: [
      provideRouter(routes, withComponentInputBinding()),
      { provide: TitleStrategy, useClass: StoreTitleStrategy },
      provideHttpClient(withInterceptors([signInAgain])),
      provideHttpClientTesting(),
    ],
  });
  return TestBed.inject(HttpTestingController);
}

/** Opens an address while the backend answers who is signed in: the admin, or nobody. */
export async function openAs(
  http: HttpTestingController,
  who: 'admin' | 'nobody',
  url: string,
): Promise<RouterTestingHarness> {
  const harness = await RouterTestingHarness.create();
  const opened = harness.navigateByUrl(url);
  await answerSession(http, who);
  if (who === 'nobody' && !url.startsWith('/admin/sign-in')) {
    // Sent to the sign-in page, which asks too.
    await answerSession(http, who);
  }
  await opened;
  TestBed.tick();
  return harness;
}

export async function answerSession(http: HttpTestingController, who: 'admin' | 'nobody') {
  const request = await vi.waitFor(() => http.expectOne({ method: 'GET', url: SESSION_URL }));
  if (who === 'admin') {
    request.flush({ username: 'admin' });
  } else {
    request.flush(SIGN_IN_REQUIRED, UNAUTHORIZED);
  }
}

export const text = (element: Element | null | undefined) =>
  (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

export function button(page: HTMLElement, label: string): HTMLButtonElement {
  const found = [...page.querySelectorAll('button')].find((each) => text(each) === label);
  if (!found) {
    throw new Error(`No "${label}" button in: ${text(page)}`);
  }
  return found;
}

export function type(page: HTMLElement, selector: string, value: string): void {
  const input = page.querySelector<HTMLInputElement>(selector)!;
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

export function item(overrides: Partial<OrderItem> = {}): OrderItem {
  return {
    id: ORDER_ID,
    number: 'PCPS-001042',
    status: 'paid',
    customerName: 'Ada Lovelace',
    units: 2,
    total: { amount: 179999800, currency: 'ARS' },
    refunded: { amount: 0, currency: 'ARS' },
    conflict: false,
    createdAt: '2026-12-24T12:00:00Z',
    ...overrides,
  };
}

export function list(items: OrderItem[], overrides: Partial<OrderList> = {}): OrderList {
  return { items, page: 0, size: 20, totalItems: items.length, totalPages: 1, ...overrides };
}

export function adminOrder(overrides: Partial<AdminOrder> = {}): AdminOrder {
  return {
    order: order(),
    paymentId: '5b1c7f0e-3f0a-4a53-9a51-1f6d0d1c2b3a',
    refundable: { amount: 0, currency: 'ARS' },
    conflictPaymentId: null,
    actions: ['ship', 'cancel'],
    updatedAt: '2026-12-24T12:00:05Z',
    ...overrides,
  };
}

/** The order once it shipped, with something left to refund. */
export function shippedOrder(refunded = 0): AdminOrder {
  const total = order().total.amount;
  return adminOrder({
    order: order({
      status: refunded > 0 ? 'partially_refunded' : 'shipped',
      refunded: { amount: refunded, currency: 'ARS' },
    }),
    refundable: { amount: total - refunded, currency: 'ARS' },
    actions: ['refund'],
  });
}
