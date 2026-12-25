import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, Router, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Language } from '../../shared/language/language';
import { StoreTitleStrategy } from '../../shared/store-title-strategy';
import { Cart } from '../cart/cart';
import { QUOTE_URL } from '../cart/cart-api';
import { line, quote } from '../cart/cart-testing';
import { MercadoPagoLoader } from './mercado-pago';
import { CARD_TOKEN, FakeMercadoPago } from './mercado-pago-testing';
import { ORDERS_URL, PAYMENT_OPTIONS_URL, PaymentOptions, TEST_CARDS_URL } from './order-api';
import { order, TEST_CARDS } from './order-testing';

const RANDOM_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

describe('CheckoutPage', () => {
  let http: HttpTestingController;
  let cart: Cart;
  let mercadoPago: FakeMercadoPago;

  beforeEach(() => {
    localStorage.clear();
    mercadoPago = new FakeMercadoPago();
    TestBed.configureTestingModule({
      providers: [
        { provide: MercadoPagoLoader, useValue: { create: async () => mercadoPago } },
        provideRouter(routes, withComponentInputBinding()),
        { provide: TitleStrategy, useClass: StoreTitleStrategy },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    cart = TestBed.inject(Cart);
  });

  afterEach(() => http.verify());

  const text = (element: Element | null | undefined) =>
    (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

  /** Opens the checkout with one Ryzen in the cart, priced and with its test cards. */
  async function open(
    state?: Record<string, unknown>,
    options: PaymentOptions = { mercadoPago: null },
  ) {
    cart.add('amd-ryzen-7-9800x3d', 2);
    const harness = await RouterTestingHarness.create();
    await TestBed.inject(Router).navigateByUrl('/checkout', { state });
    TestBed.tick();
    http
      .expectOne(QUOTE_URL)
      .flush(quote([line({ quantity: 2, total: { amount: 179999800, currency: 'ARS' } })]));
    http.expectOne(TEST_CARDS_URL).flush(TEST_CARDS);
    http.expectOne(PAYMENT_OPTIONS_URL).flush(options);
    await harness.fixture.whenStable();
    return harness;
  }

  function element<T extends Element>(harness: RouterTestingHarness, selector: string): T {
    const found = harness.routeNativeElement!.querySelector<T>(selector);
    expect(found, selector).not.toBeNull();
    return found!;
  }

  function type(harness: RouterTestingHarness, id: string, value: string) {
    const input = element<HTMLInputElement | HTMLSelectElement>(harness, `#${id}`);
    input.value = value;
    input.dispatchEvent(new Event(input instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  function fill(harness: RouterTestingHarness) {
    type(harness, 'name', ' Ada Lovelace ');
    type(harness, 'email', 'ada@example.com');
    type(harness, 'line1', 'Av. Colón 1234');
    type(harness, 'city', 'Córdoba');
    type(harness, 'province', 'Córdoba');
    type(harness, 'postalCode', 'x5000abc');
  }

  // Not whenStable: an order request in flight keeps the app busy until the test answers it.
  function submit(harness: RouterTestingHarness) {
    element<HTMLButtonElement>(harness, 'button[type="submit"]').click();
    TestBed.tick();
  }

  /** After the order is placed the page goes to the order's page, which asks for it: answer it. */
  async function answerOrderPage(id: string, body: object) {
    const request = await vi.waitFor(() => {
      TestBed.tick();
      return http.expectOne({ method: 'GET', url: `${ORDERS_URL}/${id}` });
    });
    request.flush(body);
  }

  function chooseCard(harness: RouterTestingHarness, id: string) {
    element<HTMLInputElement>(harness, `input[type="radio"][value="${id}"]`).click();
  }

  it('says when the cart is empty, without asking the backend', async () => {
    const harness = await RouterTestingHarness.create('/checkout');
    http.expectNone(QUOTE_URL);
    http.expectNone(TEST_CARDS_URL);

    expect(text(harness.routeNativeElement)).toContain('Your cart is empty.');
    expect(TestBed.inject(Title).getTitle()).toBe('Checkout · PC Parts Store');
  });

  it('shows the total the backend priced and the test cards, Approved chosen', async () => {
    const harness = await open();

    expect(text(element(harness, '[data-testid="checkout-total"]'))).toMatch(
      /^ARS\s1,799,998\.00$/,
    );
    const cards =
      harness.routeNativeElement!.querySelectorAll<HTMLInputElement>('input[type="radio"]');
    expect([...cards].map((card) => card.value)).toEqual([
      'approved',
      'insufficient-funds',
      'timeout',
    ]);
    expect(cards[0].checked).toBe(true);
    expect(text(harness.routeNativeElement)).toContain('No real card is charged.');
  });

  it('sends a cart that cannot be bought as it is back to the cart page', async () => {
    cart.add('amd-ryzen-7-9800x3d', 9);
    const harness = await RouterTestingHarness.create('/checkout');
    TestBed.tick();
    http
      .expectOne(QUOTE_URL)
      .flush(quote([line({ quantity: 9, status: 'not_enough_stock', total: null })]));
    http.expectOne(TEST_CARDS_URL).flush(TEST_CARDS);
    http.expectOne(PAYMENT_OPTIONS_URL).flush({ mercadoPago: null });
    await harness.fixture.whenStable();

    expect(harness.routeNativeElement!.querySelector('form')).toBeNull();
    expect(element<HTMLAnchorElement>(harness, 'a[href="/cart"]').textContent).toContain(
      'Review your cart',
    );
  });

  it('places nothing until the details are right, and says what is missing', async () => {
    const harness = await open();
    type(harness, 'email', 'not-an-email');
    type(harness, 'postalCode', '500');

    submit(harness);

    http.expectNone((request) => request.url.startsWith(ORDERS_URL));
    const page = text(harness.routeNativeElement);
    expect(page).toContain('Enter your name.');
    expect(page).toContain('Enter an email address');
    expect(page).toContain('Choose the province.');
    expect(element(harness, '#postalCode').getAttribute('aria-invalid')).toBe('true');
    expect(document.activeElement?.id).toBe('name');
  });

  it('places the order under a random id, empties the cart and shows the order', async () => {
    const harness = await open();
    fill(harness);
    chooseCard(harness, 'timeout');

    submit(harness);

    const request = http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`));
    const id = request.request.url.slice(ORDERS_URL.length + 1);
    expect(id).toMatch(RANDOM_UUID);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      customer: { name: 'Ada Lovelace', email: 'ada@example.com' },
      shippingAddress: {
        line1: 'Av. Colón 1234',
        line2: null,
        city: 'Córdoba',
        province: 'Córdoba',
        postalCode: 'x5000abc',
      },
      lines: [{ product: 'amd-ryzen-7-9800x3d', quantity: 2 }],
      testCard: 'timeout',
    });
    expect(text(element(harness, 'button[type="submit"]'))).toBe('Placing your order…');

    request.flush(order({ id, status: 'payment_pending' }));
    await answerOrderPage(id, order({ id, status: 'payment_pending' }));

    expect(cart.lines()).toEqual([]);
    expect(TestBed.inject(Router).url).toBe(`/orders/${id}`);
  });

  it('keeps the cart when the payment failed, for another card', async () => {
    const harness = await open();
    fill(harness);
    submit(harness);

    const request = http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`));
    request.flush(order({ status: 'payment_failed' }));
    await answerOrderPage(order().id, order({ status: 'payment_failed' }));

    expect(cart.count()).toBe(2);
  });

  it('places one order however many times the button is pressed', async () => {
    const harness = await open();
    fill(harness);

    submit(harness);
    submit(harness);

    expect(element<HTMLButtonElement>(harness, 'button[type="submit"]').disabled).toBe(true);
    http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`)).flush(order());
    await answerOrderPage(order().id, order());
  });

  it('tries again with the same id when the store could not be reached, so nothing is charged twice', async () => {
    const harness = await open();
    fill(harness);
    submit(harness);
    const first = http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`));
    first.error(new ProgressEvent('error'));
    await harness.fixture.whenStable();

    expect(text(element(harness, '[role="alert"]'))).toContain('you will not be charged twice');

    submit(harness);
    const second = http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`));
    expect(second.request.url).toBe(first.request.url);
    second.flush(order());
    await answerOrderPage(order().id, order());
  });

  it('prices the cart again when it changed since the page opened', async () => {
    const harness = await open();
    fill(harness);
    submit(harness);

    http
      .expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`))
      .flush({ code: 'checkout.cart_not_ready' }, { status: 409, statusText: 'Conflict' });
    TestBed.tick();
    http
      .expectOne(QUOTE_URL)
      .flush(quote([line({ quantity: 2, total: { amount: 179999800, currency: 'ARS' } })]));
    await harness.fixture.whenStable();

    expect(text(element(harness, '[role="alert"]'))).toContain('Something in your cart changed');
  });

  it('says when payments are not available', async () => {
    const harness = await open();
    fill(harness);
    submit(harness);

    http
      .expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`))
      .flush({ code: 'checkout.payments_unavailable' }, { status: 503, statusText: 'Unavailable' });
    await harness.fixture.whenStable();

    expect(text(element(harness, '[role="alert"]'))).toContain(
      'Payments are not available right now.',
    );
    expect(element<HTMLButtonElement>(harness, 'button[type="submit"]').disabled).toBe(false);
  });

  it('fills in the details of a failed order, to try another card', async () => {
    const harness = await open({ order: order({ status: 'payment_failed' }) });

    expect(element<HTMLInputElement>(harness, '#name').value).toBe('Ada Lovelace');
    expect(element<HTMLInputElement>(harness, '#line2').value).toBe('Piso 3');
    expect(element<HTMLSelectElement>(harness, '#province').value).toBe('Córdoba');
    expect(element<HTMLInputElement>(harness, '#postalCode').value).toBe('X5000ABC');
  });

  describe('with Mercado Pago', () => {
    async function openWithItsForm() {
      const harness = await open(undefined, { mercadoPago: { publicKey: 'test-key' } });
      fill(harness);
      chooseCard(harness, 'mercado-pago');
      await harness.fixture.whenStable();
      return harness;
    }

    function enterCard(harness: RouterTestingHarness) {
      mercadoPago.typeNumber();
      type(harness, 'card-holder', 'APRO');
      type(harness, 'card-dni', '12345678');
    }

    const placed = () =>
      vi.waitFor(() => http.expectOne((each) => each.url.startsWith(`${ORDERS_URL}/`)));

    it('is offered only when the store has its key, and its form opens when it is chosen', async () => {
      const harness = await open(undefined, { mercadoPago: { publicKey: 'test-key' } });
      expect(text(element(harness, 'label:has(input[value="mercado-pago"])'))).toContain(
        'Mercado Pago, in test mode',
      );
      expect(harness.routeNativeElement!.querySelector('app-mercado-pago-form')).toBeNull();
      expect(mercadoPago.created).toBe(0);

      chooseCard(harness, 'mercado-pago');
      await harness.fixture.whenStable();

      expect(element(harness, 'app-mercado-pago-form')).not.toBeNull();
      expect(mercadoPago.created).toBe(3);
    });

    it('places the order with the card’s brand and token, and sends the same ones again', async () => {
      const harness = await openWithItsForm();
      enterCard(harness);

      submit(harness);
      const first = await placed();
      expect(first.request.body).toMatchObject({
        mercadoPago: { brand: 'visa', token: CARD_TOKEN },
      });
      expect(first.request.body).not.toHaveProperty('testCard');
      first.error(new ProgressEvent('error'));
      await harness.fixture.whenStable();

      submit(harness);
      const second = await placed();
      expect(second.request.url).toBe(first.request.url);
      expect(second.request.body).toEqual(first.request.body);
      expect(mercadoPago.holders).toHaveLength(1);
      second.flush(order());
      await answerOrderPage(order().id, order());
    });

    it('sends the same card again after a look at another one, or in another language', async () => {
      const harness = await openWithItsForm();
      enterCard(harness);
      submit(harness);
      const first = await placed();
      first.error(new ProgressEvent('error'));
      await harness.fixture.whenStable();

      chooseCard(harness, 'timeout');
      await harness.fixture.whenStable();
      expect(element<HTMLElement>(harness, 'app-mercado-pago-form').hidden).toBe(true);
      chooseCard(harness, 'mercado-pago');
      TestBed.inject(Language).current.set('es');
      TestBed.tick();
      http.expectOne(TEST_CARDS_URL).flush(TEST_CARDS);
      await harness.fixture.whenStable();
      mercadoPago.token = async () => ({ id: 'b'.repeat(32) });

      submit(harness);
      const second = await placed();
      expect(second.request.body).toEqual(first.request.body);
      second.flush(order());
      await answerOrderPage(order().id, order());
    });

    it('keeps its form when the cart changes and the store cannot say again that it takes it', async () => {
      const harness = await openWithItsForm();
      enterCard(harness);

      cart.setQuantity('amd-ryzen-7-9800x3d', 1);
      TestBed.tick();
      http.expectOne(QUOTE_URL).flush(quote([line({ quantity: 1 })]));
      http.match(TEST_CARDS_URL).forEach((request) => request.flush(TEST_CARDS));
      const asked = http.match(PAYMENT_OPTIONS_URL);
      asked.forEach((request) => request.error(new ProgressEvent('error')));
      await harness.fixture.whenStable();

      expect(asked.length).toBeGreaterThan(0);
      expect(element<HTMLInputElement>(harness, '#card-dni').value).toBe('12345678');
      expect(mercadoPago.created).toBe(3);
    });

    it('places nothing while the card is wrong, and lets it be fixed', async () => {
      const harness = await openWithItsForm();
      enterCard(harness);
      mercadoPago.token = () => Promise.reject([{ field: 'securityCode' }]);

      submit(harness);

      await vi.waitFor(() =>
        expect(text(harness.routeNativeElement)).toContain('Enter the code on the card.'),
      );
      expect(element<HTMLButtonElement>(harness, 'button[type="submit"]').disabled).toBe(false);
    });

    it('places nothing when the customer leaves before Mercado Pago answers', async () => {
      const harness = await openWithItsForm();
      enterCard(harness);
      let answer!: (token: { id: string }) => void;
      mercadoPago.token = () => new Promise((resolve) => (answer = resolve));
      submit(harness);
      await vi.waitFor(() => expect(mercadoPago.holders).toHaveLength(1));

      await TestBed.inject(Router).navigateByUrl('/no-such-page');
      answer({ id: CARD_TOKEN });
      await new Promise((resolve) => setTimeout(resolve, 10));

      http.expectNone((each) => each.url.startsWith(`${ORDERS_URL}/`));
    });
  });

  it('changes to Spanish without losing what was typed', async () => {
    const harness = await open();
    fill(harness);
    type(harness, 'email', 'ada');
    element<HTMLButtonElement>(harness, 'button[type="submit"]').click();

    TestBed.inject(Language).current.set('es');
    TestBed.tick();
    http.expectNone(QUOTE_URL);
    const cards = http.expectOne(TEST_CARDS_URL);
    expect(cards.request.headers.get('Accept-Language')).toBe('es');
    cards.flush([{ id: 'approved', label: 'Aprobada', description: 'El pago se autoriza.' }]);
    await harness.fixture.whenStable();

    expect(text(element(harness, 'h1'))).toBe('Finalizar compra');
    expect(text(element(harness, 'label[for="name"]'))).toBe('Nombre y apellido');
    expect(element<HTMLInputElement>(harness, '#name').value).toBe(' Ada Lovelace ');
    expect(element<HTMLSelectElement>(harness, '#province').value).toBe('Córdoba');
    expect(text(element(harness, '#email-error'))).toBe(
      'Escribí una dirección de email, como ada@example.com.',
    );
    expect(text(element(harness, 'label:has(input[value="approved"])'))).toContain('Aprobada');
    expect(element<HTMLInputElement>(harness, 'input[value="approved"]').checked).toBe(true);
    expect(text(element(harness, 'button[type="submit"]'))).toBe('Hacer el pedido');
    expect(TestBed.inject(Title).getTitle()).toBe('Finalizar compra · PC Parts Store');
  });
});
