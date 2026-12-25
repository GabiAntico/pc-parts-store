import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { RouterTestingHarness } from '@angular/router/testing';
import { Language } from '../../shared/language/language';
import { ORDER_ID, order } from '../checkout/order-testing';
import { ADMIN_ORDERS_URL, AdminOrder } from './admin-api';
import {
  adminOrder,
  button,
  configureBackOffice,
  openAs,
  shippedOrder,
  text,
  type,
} from './admin-testing';

const URL = `${ADMIN_ORDERS_URL}/${ORDER_ID}`;

describe('OrderDetailPage', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(() => (http = configureBackOffice()));
  afterEach(() => http.verify());

  const page = () => harness.routeNativeElement!;
  const amounts = () =>
    [...page().querySelectorAll('[data-testid="amounts"] > div')].map(
      (row) => `${text(row.querySelector('dt'))}: ${text(row.querySelector('dd'))}`,
    );

  async function open(body: AdminOrder): Promise<void> {
    harness = await openAs(http, 'admin', `/admin/orders/${ORDER_ID}`);
    http.expectOne({ method: 'GET', url: URL }).flush(body);
    await harness.fixture.whenStable();
  }

  async function press(label: string): Promise<void> {
    button(page(), label).click();
    await harness.fixture.whenStable();
  }

  /** Sends the refund form and returns its request. */
  async function refund(amount: string) {
    type(page(), '#amount', amount);
    page()
      .querySelector('form')!
      .dispatchEvent(new Event('submit', { cancelable: true }));
    await harness.fixture.whenStable();
    return http.expectOne((each) => each.url.startsWith(`${URL}/refunds/`));
  }

  it('shows the order, its payment and only what can be done with it', async () => {
    await open(adminOrder());

    expect(text(page().querySelector('h1'))).toBe('PCPS-001042');
    expect(text(page())).toContain('ada@example.com');
    expect(text(page())).toMatch(/Payment ?Authorized ?5b1c7f0e-3f0a-4a53-9a51-1f6d0d1c2b3a/);
    expect(amounts()).toEqual(['Total: ARS 1,799,998.00']);
    const actions = page().querySelector('[aria-labelledby="actions-heading"]')!;
    expect([...actions.querySelectorAll('button')].map(text)).toEqual(['Ship', 'Cancel order']);
    expect(TestBed.inject(Title).getTitle()).toBe('PCPS-001042, back office · PC Parts Store');
  });

  it('ships an order only once it is confirmed', async () => {
    await open(adminOrder());

    await press('Ship');
    expect(text(page())).toContain('Ship this order? The money held on the card is taken.');
    http.expectNone(`${URL}/ship`);
    await press('Ship and take the payment');
    http.expectOne({ method: 'POST', url: `${URL}/ship` }).flush(shippedOrder());
    await harness.fixture.whenStable();

    expect(text(page().querySelector('[role="status"]'))).toBe(
      'The order shipped, and its payment was taken.',
    );
    expect(document.activeElement).toBe(page().querySelector('[role="status"]'));
    expect(button(page(), 'Refund')).toBeTruthy();
  });

  it('changes nothing when the admin thinks better of it', async () => {
    await open(adminOrder());

    await press('Cancel order');
    await press('Not now');

    http.expectNone(`${URL}/cancel`);
    expect(button(page(), 'Cancel order')).toBeTruthy();
  });

  it('offers to refund everything left, and refunds a part', async () => {
    await open(shippedOrder(1000000));
    await press('Refund');
    expect(page().querySelector<HTMLInputElement>('#amount')!.value).toBe('1789998');

    const sent = await refund('1500.5');
    expect(sent.request.method).toBe('PUT');
    expect(sent.request.body).toEqual({ amount: 150050 });
    sent.flush(shippedOrder(1150050));
    await harness.fixture.whenStable();

    expect(amounts()).toEqual([
      'Total: ARS 1,799,998.00',
      'Refunded: ARS 11,500.50',
      'Left to refund: ARS 1,788,497.50',
    ]);
  });

  it.each(['', '0', '-5', '10.005', '1799998.01'])('refuses to refund "%s"', async (amount) => {
    await open(shippedOrder());
    await press('Refund');

    type(page(), '#amount', amount);
    await press('Refund');

    http.expectNone((each) => each.method === 'PUT');
    expect(page().querySelector('#amount')!.getAttribute('aria-invalid')).toBe('true');
    expect(text(page().querySelector('#amount-help'))).toBe(
      'Enter an amount from ARS 0.01 to ARS 1,799,998.00, to the cent.',
    );
  });

  it('sends a refund nobody confirmed again as the same one, and the next as another', async () => {
    await open(shippedOrder());
    await press('Refund');
    const detail = 'The payment service did not confirm it. Try again: it is never done twice.';

    const first = await refund('100');
    first.flush(
      { code: 'order.payment_unavailable', detail },
      { status: 503, statusText: 'Unavailable' },
    );
    await harness.fixture.whenStable();
    expect(text(page().querySelector('[role="alert"]'))).toBe(detail);

    // Even after closing the form and opening it again.
    await press('Not now');
    await press('Refund');
    const second = await refund('100');
    expect(second.request.url).toBe(first.request.url);
    second.flush(shippedOrder(10000));
    await harness.fixture.whenStable();

    await press('Refund');
    const third = await refund('100');
    expect(third.request.url).not.toBe(first.request.url);
    third.flush(shippedOrder(20000));
  });

  it('starts another refund after one that was done with another amount', async () => {
    await open(shippedOrder());
    await press('Refund');

    const first = await refund('100');
    first.flush(
      { code: 'order.refund_exists', detail: 'Sent with another amount.' },
      { status: 409, statusText: 'Conflict' },
    );
    TestBed.tick();
    http.expectOne({ method: 'GET', url: URL }).flush(shippedOrder(5000));
    await harness.fixture.whenStable();
    expect(text(page().querySelector('[role="alert"]'))).toBe(
      'This refund was already made, with another amount. Check what is left before making a new one.',
    );

    await press('Refund');
    const second = await refund('100');
    expect(second.request.url).not.toBe(first.request.url);
    second.flush(shippedOrder(15000));
  });

  it('explains a refusal and shows the order as it is now', async () => {
    await open(adminOrder());
    await press('Ship');
    await press('Ship and take the payment');

    http
      .expectOne(`${URL}/ship`)
      .flush(
        { code: 'order.payment_rejected', detail: 'The payment service does not allow it.' },
        { status: 409, statusText: 'Conflict' },
      );
    TestBed.tick();
    http
      .expectOne({ method: 'GET', url: URL })
      .flush(adminOrder({ order: order({ status: 'cancelled' }), actions: [] }));
    await harness.fixture.whenStable();

    expect(text(page().querySelector('[role="alert"]'))).toBe(
      'The payment service does not allow it.',
    );
    expect(text(page().querySelector('app-status-badge'))).toBe('Cancelled');
  });

  it.each([
    [409, { code: 'order.brand_new' }, 'The store could not do it.'],
    [502, 'Bad Gateway', 'The store could not be reached.'],
  ])('tells an answer it does not know (%i) from none', async (status, body, expected) => {
    await open(shippedOrder());
    await press('Refund');

    (await refund('100')).flush(body, { status, statusText: 'No' });
    TestBed.tick();
    http.match({ method: 'GET', url: URL }).forEach((again) => again.flush(shippedOrder()));
    await harness.fixture.whenStable();

    expect(text(page().querySelector('[role="alert"]'))).toContain(expected);
  });

  it('releases the money held for an order that failed', async () => {
    const failed = order({ status: 'payment_failed' });
    await open(
      adminOrder({ order: failed, conflictPaymentId: 'conflicting', actions: ['release'] }),
    );
    expect(text(page())).toContain("This order's payment may hold money it should not");

    await press('Release the money');
    await press('Give the money back');
    http
      .expectOne({ method: 'POST', url: `${URL}/release` })
      .flush(adminOrder({ order: failed, actions: [] }));
    await harness.fixture.whenStable();

    expect(text(page())).toContain('The money was given back.');
    expect(text(page())).not.toContain('may hold money');
  });

  it('says when there is no such order', async () => {
    harness = await openAs(http, 'admin', `/admin/orders/${ORDER_ID}`);
    http
      .expectOne(URL)
      .flush({ code: 'order.not_found' }, { status: 404, statusText: 'Not Found' });
    await harness.fixture.whenStable();

    expect(text(page().querySelector('h1'))).toBe('Order not found');
  });

  it('changes to Spanish with a refund half done, and explains what went wrong in it', async () => {
    await open(shippedOrder());
    await press('Refund');
    type(page(), '#amount', '0');
    await press('Refund');

    TestBed.inject(Language).current.set('es');
    await harness.fixture.whenStable();
    // Asking for the order again would close the form.
    http.expectNone(URL);
    expect(page().querySelector<HTMLInputElement>('#amount')!.value).toBe('0');
    expect(text(page().querySelector('label[for="amount"]'))).toBe('Monto (ARS)');
    expect(text(page().querySelector('#amount-help'))).toMatch(/^Escribí un monto entre /);

    const sent = await refund('100');
    sent.flush(
      { code: 'order.payment_unavailable', detail: 'In English.' },
      { status: 503, statusText: 'Unavailable' },
    );
    await harness.fixture.whenStable();
    expect(text(page().querySelector('[role="alert"]'))).toBe(
      'El servicio de pagos no lo confirmó. Volvé a intentar: nunca se hace dos veces.',
    );
    expect(button(page(), 'Reembolsar')).toBeTruthy();
    expect(TestBed.inject(Title).getTitle()).toBe('PCPS-001042, administración · PC Parts Store');
  });

  it.each([
    ['declined', 'insufficient_funds', /Pago ?Rechazado ?Fondos insuficientes/],
    // One the store does not know yet, as it comes.
    ['declined', 'brand_new_code', /Pago ?Rechazado ?Brand new code/],
  ])('says in Spanish that the payment is %s: %s', async (status, reason, expected) => {
    TestBed.inject(Language).current.set('es');
    await open(
      adminOrder({
        order: order({ status: 'payment_failed', payment: { status, reason } }),
        actions: [],
      }),
    );

    expect(text(page().querySelector('app-status-badge'))).toBe('Pago fallido');
    expect(text(page().querySelector('aside'))).toMatch(expected);
  });
});
