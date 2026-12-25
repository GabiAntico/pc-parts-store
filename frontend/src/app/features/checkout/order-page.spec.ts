import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Language } from '../../shared/language/language';
import { StoreTitleStrategy } from '../../shared/store-title-strategy';
import { ORDERS_URL } from './order-api';
import { ORDER_ID, order } from './order-testing';
import { ORDER_REFRESH, OrderRefresh } from './order-page';

describe('OrderPage', () => {
  let http: HttpTestingController;
  // Slow unless a test says otherwise, so the other tests see only their own requests.
  let refresh: { -readonly [key in keyof OrderRefresh]: OrderRefresh[key] };

  beforeEach(() => {
    refresh = { everyMs: 60_000, tries: 3 };
    TestBed.configureTestingModule({
      providers: [
        { provide: ORDER_REFRESH, useFactory: () => refresh },
        provideRouter(routes, withComponentInputBinding()),
        { provide: TitleStrategy, useClass: StoreTitleStrategy },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const text = (element: Element | null | undefined) =>
    (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

  async function open(body: object | null, error?: { status: number; statusText: string }) {
    const harness = await RouterTestingHarness.create(`/orders/${ORDER_ID}`);
    TestBed.tick();
    http.expectOne(`${ORDERS_URL}/${ORDER_ID}`).flush(body, error);
    await harness.fixture.whenStable();
    return harness;
  }

  it('shows a paid order: its number, products, total and address', async () => {
    const harness = await open(order());
    const page = text(harness.routeNativeElement);

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe(
      'Thank you: your order is paid',
    );
    expect(page).toContain('Order PCPS-001042');
    expect(page).toMatch(/2 × ARS\s899,999\.00/);
    expect(
      text(harness.routeNativeElement!.querySelector('[data-testid="order-total"]')),
    ).toContain('1,799,998');
    expect(text(harness.routeNativeElement!.querySelector('address'))).toBe(
      'Ada Lovelace Av. Colón 1234 Piso 3 X5000ABC Córdoba Córdoba',
    );
    expect(page).toContain('Test card Approved');
    expect(TestBed.inject(Title).getTitle()).toBe('Order PCPS-001042 · PC Parts Store');
  });

  it('says why a payment was declined and offers another card, with the order’s details', async () => {
    const failed = order({
      status: 'payment_failed',
      payment: { status: 'declined', reason: 'insufficient_funds' },
    });
    const harness = await open(failed);

    expect(text(harness.routeNativeElement)).toContain(
      'The card was declined: not enough funds. Nothing was charged.',
    );
    const another =
      harness.routeNativeElement!.querySelector<HTMLAnchorElement>('a[href="/checkout"]');
    expect(text(another)).toBe('Try another card');
  });

  it('says a refused payment charged nothing', async () => {
    const harness = await open(
      order({
        status: 'payment_failed',
        payment: { status: 'refused', reason: 'orchestrator_400' },
      }),
    );

    expect(text(harness.routeNativeElement)).toContain(
      'The payment service could not process it. Nothing was charged.',
    );
  });

  it('says how much went back to the card', async () => {
    const harness = await open(
      order({ status: 'partially_refunded', refunded: { amount: 1000050, currency: 'ARS' } }),
    );

    expect(text(harness.routeNativeElement)).toContain('ARS 10,000.50 went back to your card.');
  });

  it('tries an unanswered payment again with the order as it was placed', async () => {
    const harness = await open(order({ status: 'awaiting_payment', payment: null }));
    const button = harness.routeNativeElement!.querySelector<HTMLButtonElement>('section button')!;
    expect(text(button)).toBe('Try the payment again');

    button.click();
    await harness.fixture.whenStable();

    const request = http.expectOne(`${ORDERS_URL}/${ORDER_ID}`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      customer: { name: 'Ada Lovelace', email: 'ada@example.com' },
      shippingAddress: order().shippingAddress,
      lines: [{ product: 'amd-ryzen-7-9800x3d', quantity: 2 }],
      testCard: 'approved',
    });
    request.flush(order());
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe(
      'Thank you: your order is paid',
    );
  });

  it('checks a pending payment again, and says so when the store cannot be reached', async () => {
    const harness = await open(
      order({
        status: 'payment_pending',
        payment: { status: 'unknown', reason: 'processor_timeout' },
      }),
    );
    harness.routeNativeElement!.querySelector<HTMLButtonElement>('section button')!.click();
    await harness.fixture.whenStable();

    http.expectOne(`${ORDERS_URL}/${ORDER_ID}`).error(new ProgressEvent('error'));
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('[role="alert"]'))).toContain(
      'could not be reached',
    );
    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe(
      'Your payment is being confirmed',
    );
  });

  const pause = () => new Promise((resolve) => setTimeout(resolve, 30));
  const check = () =>
    vi.waitFor(() => http.expectOne({ method: 'GET', url: `${ORDERS_URL}/${ORDER_ID}` }));

  it('follows a pending payment by itself until it ends, then stops', async () => {
    refresh.everyMs = 1;
    const pending = order({
      status: 'payment_pending',
      payment: { status: 'unknown', reason: 'processor_timeout' },
    });
    const harness = await open(pending);
    expect(text(harness.routeNativeElement)).toContain('This page updates by itself');

    (await check()).flush(pending);
    (await check()).flush(order());
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe(
      'Thank you: your order is paid',
    );
    expect(harness.routeNativeElement!.querySelector('section')!.getAttribute('aria-live')).toBe(
      'polite',
    );
    expect(text(harness.routeNativeElement)).not.toContain('updates by itself');
    await pause();
    http.expectNone(`${ORDERS_URL}/${ORDER_ID}`);
  });

  it('keeps the order on the page when a check fails, and gives up after a while', async () => {
    refresh.everyMs = 1;
    refresh.tries = 2;
    const awaiting = order({ status: 'awaiting_payment', payment: null });
    const harness = await open(awaiting);

    (await check()).error(new ProgressEvent('error'));
    (await check()).flush(awaiting);
    await harness.fixture.whenStable();
    await pause();

    http.expectNone(`${ORDERS_URL}/${ORDER_ID}`);
    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe(
      'Your order is placed, but not paid yet',
    );
    expect(text(harness.routeNativeElement)).not.toContain('updates by itself');
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')).toBeNull();
  });

  it('never follows an order whose payment has ended', async () => {
    refresh.everyMs = 1;
    const harness = await open(order());
    await pause();

    http.expectNone(`${ORDERS_URL}/${ORDER_ID}`);
    expect(text(harness.routeNativeElement)).not.toContain('updates by itself');
  });

  it('says when there is no such order', async () => {
    const harness = await open(
      { code: 'order.not_found' },
      { status: 404, statusText: 'Not Found' },
    );

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe('Order not found');
    expect(TestBed.inject(Title).getTitle()).toBe('Order not found · PC Parts Store');
  });

  it('shows the order in Spanish, with its card, and asks for it so again', async () => {
    refresh.everyMs = 10;
    TestBed.inject(Language).current.set('es');
    const harness = await RouterTestingHarness.create(`/orders/${ORDER_ID}`);
    TestBed.tick();
    const waiting = order({
      status: 'payment_pending',
      testCard: { id: 'timeout', label: 'Sin respuesta' },
      payment: { status: 'unknown', reason: null },
    });
    const first = http.expectOne(`${ORDERS_URL}/${ORDER_ID}`);
    expect(first.request.headers.get('Accept-Language')).toBe('es');
    first.flush(waiting);
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;
    expect(text(view.querySelector('h1'))).toBe('Estamos confirmando tu pago');
    expect(text(view.querySelector('section button'))).toBe('Consultar de nuevo');
    expect(text(view.querySelector('aside'))).toContain('Tarjeta de prueba Sin respuesta');
    expect(TestBed.inject(Title).getTitle()).toBe('Pedido PCPS-001042 · PC Parts Store');

    const check = await vi.waitFor(() => http.expectOne(`${ORDERS_URL}/${ORDER_ID}`));
    expect(check.request.headers.get('Accept-Language')).toBe('es');
    check.flush(
      order({
        status: 'payment_failed',
        payment: { status: 'declined', reason: 'insufficient_funds' },
      }),
    );
    await harness.fixture.whenStable();

    expect(text(view)).toContain(
      'La tarjeta fue rechazada: no tiene fondos suficientes. No se cobró nada.',
    );
  });
});
