import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Language } from '../../shared/language/language';
import { StoreTitleStrategy } from '../../shared/store-title-strategy';
import { Cart } from './cart';
import { QUOTE_URL } from './cart-api';
import { line, quote } from './cart-testing';

describe('CartPage', () => {
  let http: HttpTestingController;
  let cart: Cart;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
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

  async function open() {
    const harness = await RouterTestingHarness.create('/cart');
    TestBed.tick();
    return harness;
  }

  const text = (element: Element | null | undefined) =>
    (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

  it('says when the cart is empty, without asking the backend', async () => {
    const harness = await open();
    http.expectNone(QUOTE_URL);

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe('Your cart');
    expect(text(harness.routeNativeElement)).toContain('Your cart is empty.');
    expect(TestBed.inject(Title).getTitle()).toBe('Cart · PC Parts Store');
  });

  it('asks the backend for the prices and shows its total', async () => {
    cart.add('amd-ryzen-7-9800x3d', 2);
    cart.add('kingston-nv3-1tb');
    const harness = await open();

    const request = http.expectOne(QUOTE_URL);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      lines: [
        { product: 'amd-ryzen-7-9800x3d', quantity: 2 },
        { product: 'kingston-nv3-1tb', quantity: 1 },
      ],
    });
    request.flush(
      quote([
        line({ quantity: 2, total: { amount: 179999800, currency: 'ARS' } }),
        line({
          slug: 'kingston-nv3-1tb',
          product: {
            slug: 'kingston-nv3-1tb',
            name: 'NV3 1 TB',
            brand: 'Kingston',
            price: { amount: 8999900, currency: 'ARS' },
            stock: 20,
          },
          total: { amount: 8999900, currency: 'ARS' },
        }),
      ]),
    );
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    const items = [...view.querySelectorAll('ul[aria-label="Products in your cart"] > li')];
    expect(items).toHaveLength(2);
    expect(text(items[0])).toContain('Ryzen 7 9800X3D');
    expect(text(items[0])).toContain('ARS 899,999.00 each');
    expect(text(items[0])).toContain('ARS 1,799,998.00');
    expect(text(view.querySelector('[data-testid="cart-total"]'))).toBe('ARS 1,889,997.00');
    expect(text(view.querySelector('aside'))).toContain('3 items');
    expect(text(view.querySelector('aside'))).not.toContain('cannot be bought');
    expect(text(view.querySelector('aside a[href="/checkout"]'))).toBe('Check out');
  });

  it('asks again when a quantity changes, offering no more than the stock', async () => {
    cart.add('amd-ryzen-7-9800x3d');
    const harness = await open();
    http.expectOne(QUOTE_URL).flush(quote([line({ product: { ...line().product!, stock: 4 } })]));
    await harness.fixture.whenStable();

    const select = harness.routeNativeElement!.querySelector('select')!;
    expect([...select.options].map((option) => option.value)).toEqual(['1', '2', '3', '4']);
    expect(select.labels?.[0]?.textContent?.trim()).toBe('Quantity of Ryzen 7 9800X3D');
    select.value = '3';
    select.dispatchEvent(new Event('change'));
    TestBed.tick();

    expect(cart.quantity('amd-ryzen-7-9800x3d')).toBe(3);
    expect(http.expectOne(QUOTE_URL).request.body).toEqual({
      lines: [{ product: 'amd-ryzen-7-9800x3d', quantity: 3 }],
    });
  });

  it('removes a product, and shows the empty cart after the last one', async () => {
    cart.add('amd-ryzen-7-9800x3d');
    const harness = await open();
    http.expectOne(QUOTE_URL).flush(quote([line()]));
    await harness.fixture.whenStable();

    harness
      .routeNativeElement!.querySelector<HTMLButtonElement>(
        'button[aria-label="Remove Ryzen 7 9800X3D"]',
      )!
      .click();
    await harness.fixture.whenStable();

    expect(cart.lines()).toEqual([]);
    expect(text(harness.routeNativeElement)).toContain('Your cart is empty.');
  });

  it('marks the lines that cannot be bought as they are', async () => {
    cart.add('crucial-pro-64gb', 3);
    cart.add('sapphire-rx-9070-xt');
    cart.add('toaster-3000');
    const harness = await open();
    http.expectOne(QUOTE_URL).flush(
      quote([
        line({
          slug: 'crucial-pro-64gb',
          product: { ...line().product!, slug: 'crucial-pro-64gb', name: 'Pro 64 GB', stock: 2 },
          quantity: 3,
          status: 'not_enough_stock',
          total: null,
        }),
        line({
          slug: 'sapphire-rx-9070-xt',
          product: { ...line().product!, name: 'RX 9070 XT', stock: 0 },
          status: 'out_of_stock',
          total: null,
        }),
        line({ slug: 'toaster-3000', product: null, status: 'not_found', total: null }),
      ]),
    );
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;
    const items = [...view.querySelectorAll('ul[aria-label="Products in your cart"] > li')];

    expect(text(items[0])).toContain('Only 2 left: lower the quantity to buy it.');
    expect([...items[0].querySelectorAll('option')].map((option) => option.value)).toEqual([
      '1',
      '2',
      '3',
    ]);
    expect(text(items[1])).toContain('Out of stock: remove it to check out.');
    expect(items[1].querySelector('select')).toBeNull();
    expect(text(items[2])).toContain('toaster-3000');
    expect(text(items[2])).toContain('No longer sold: remove it to check out.');
    expect(text(view.querySelector('[data-testid="cart-total"]'))).toBe('ARS 0.00');
    expect(text(view.querySelector('aside [role="status"]'))).toContain(
      'Some products cannot be bought as they are',
    );
    expect(view.querySelector('a[href="/checkout"]')).toBeNull();
  });

  it('offers to empty a cart the backend refuses', async () => {
    cart.add('amd-ryzen-7-9800x3d');
    const harness = await open();
    http
      .expectOne(QUOTE_URL)
      .flush({ code: 'cart.duplicate_product' }, { status: 400, statusText: 'Bad Request' });
    await harness.fixture.whenStable();

    const alert = harness.routeNativeElement!.querySelector('[role="alert"]')!;
    expect(text(alert)).toContain('Your cart could not be read');
    alert.querySelector('button')!.click();
    await harness.fixture.whenStable();

    expect(cart.lines()).toEqual([]);
    expect(text(harness.routeNativeElement)).toContain('Your cart is empty.');
  });

  it('offers to try again when the prices cannot be loaded', async () => {
    cart.add('amd-ryzen-7-9800x3d');
    const harness = await open();
    http.expectOne(QUOTE_URL).flush(null, { status: 503, statusText: 'Service Unavailable' });
    await harness.fixture.whenStable();

    const alert = harness.routeNativeElement!.querySelector('[role="alert"]')!;
    expect(text(alert)).toContain("The cart's prices could not be loaded.");
    alert.querySelector('button')!.click();
    TestBed.tick();
    http.expectOne(QUOTE_URL).flush(quote([line()]));
    await harness.fixture.whenStable();

    expect(harness.routeNativeElement!.querySelector('[role="alert"]')).toBeNull();
    expect(text(harness.routeNativeElement!.querySelector('[data-testid="cart-total"]'))).toBe(
      'ARS 899,999.00',
    );
  });

  it('shows the cart in Spanish, without pricing it again', async () => {
    cart.add('amd-ryzen-7-9800x3d', 2);
    cart.add('toaster-3000');
    const harness = await open();
    http
      .expectOne(QUOTE_URL)
      .flush(
        quote([
          line({ quantity: 2, total: { amount: 179999800, currency: 'ARS' } }),
          line({ slug: 'toaster-3000', product: null, status: 'not_found', total: null }),
        ]),
      );
    await harness.fixture.whenStable();

    TestBed.inject(Language).current.set('es');
    await harness.fixture.whenStable();
    http.expectNone(QUOTE_URL);
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('Tu carrito');
    expect(view.querySelector('ul[aria-label="Productos en tu carrito"]')).not.toBeNull();
    expect(view.querySelector('button[aria-label="Quitar Ryzen 7 9800X3D"]')).not.toBeNull();
    expect(text(view)).toContain('Ya no se vende: quitalo para seguir con la compra.');
    expect(text(view.querySelector('aside'))).toContain('2 unidades');
  });
});
