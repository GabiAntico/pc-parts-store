import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Language } from '../../shared/language/language';
import { Cart } from '../cart/cart';
import { product } from './catalog-testing';

describe('ProductPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const text = (element: Element | null | undefined) =>
    (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

  it('shows the product, its price, its stock and every specification', async () => {
    const harness = await RouterTestingHarness.create('/products/amd-ryzen-7-9800x3d');
    TestBed.tick();
    http.expectOne('/api/v1/products/amd-ryzen-7-9800x3d').flush(product({ stock: 2 }));
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('Ryzen 7 9800X3D');
    expect(text(view.querySelector('aside'))).toContain('ARS 899,999.00');
    expect(text(view.querySelector('aside'))).toContain('Only 2 left');
    expect([...view.querySelectorAll('dt')].map(text)).toEqual(['Cores', 'Socket', 'Power']);
    expect(text(view.querySelector('nav[aria-label="Breadcrumb"]'))).toContain('Processors');
    expect(TestBed.inject(Title).getTitle()).toBe('Ryzen 7 9800X3D · PC Parts Store');
  });

  it('adds the product to the cart, up to what can be bought', async () => {
    const harness = await RouterTestingHarness.create('/products/amd-ryzen-7-9800x3d');
    TestBed.tick();
    http.expectOne('/api/v1/products/amd-ryzen-7-9800x3d').flush(product({ stock: 2 }));
    await harness.fixture.whenStable();
    const aside = harness.routeNativeElement!.querySelector('aside')!;
    const button = aside.querySelector('button')!;

    expect(text(button)).toBe('Add to cart');
    expect(text(aside.querySelector('[role="status"]'))).toBe('');
    button.click();
    await harness.fixture.whenStable();
    expect(TestBed.inject(Cart).quantity('amd-ryzen-7-9800x3d')).toBe(1);
    expect(text(aside.querySelector('[role="status"]'))).toBe('1 in your cart. View cart');

    button.click();
    await harness.fixture.whenStable();
    expect(text(aside.querySelector('[role="status"]'))).toBe(
      '2 in your cart, the most you can buy. View cart',
    );
    expect(button.disabled).toBe(true);
  });

  it('says when the cart holds more than is left', async () => {
    TestBed.inject(Cart).add('amd-ryzen-7-9800x3d', 3);
    const harness = await RouterTestingHarness.create('/products/amd-ryzen-7-9800x3d');
    TestBed.tick();
    http.expectOne('/api/v1/products/amd-ryzen-7-9800x3d').flush(product({ stock: 2 }));
    await harness.fixture.whenStable();
    const aside = harness.routeNativeElement!.querySelector('aside')!;

    expect(text(aside.querySelector('[role="status"]'))).toBe(
      '3 in your cart, more than the 2 left. View cart',
    );
    expect(aside.querySelector('button')!.disabled).toBe(true);
  });

  it('offers no button for a product out of stock', async () => {
    const harness = await RouterTestingHarness.create('/products/amd-ryzen-7-9800x3d');
    TestBed.tick();
    http.expectOne('/api/v1/products/amd-ryzen-7-9800x3d').flush(product({ stock: 0 }));
    await harness.fixture.whenStable();

    expect(harness.routeNativeElement!.querySelector('aside button')).toBeNull();
    expect(text(harness.routeNativeElement!.querySelector('aside'))).toContain('Out of stock');
  });

  it('shows the product in Spanish', async () => {
    TestBed.inject(Language).current.set('es');
    TestBed.inject(Cart).add('amd-ryzen-7-9800x3d', 2);
    const harness = await RouterTestingHarness.create('/products/amd-ryzen-7-9800x3d');
    TestBed.tick();
    const request = http.expectOne('/api/v1/products/amd-ryzen-7-9800x3d');
    expect(request.request.headers.get('Accept-Language')).toBe('es');
    request.flush(product({ stock: 2 }));
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('nav a'))).toBe('Catálogo');
    expect(text(view.querySelector('h2'))).toBe('Especificaciones');
    expect(text(view.querySelector('aside button'))).toBe('Agregar al carrito');
    expect(text(view.querySelector('aside [role="status"]'))).toBe(
      'Tenés 2 en el carrito, el máximo que podés comprar. Ver el carrito',
    );
  });

  it('says when the product does not exist', async () => {
    const harness = await RouterTestingHarness.create('/products/toaster');
    TestBed.tick();
    http
      .expectOne('/api/v1/products/toaster')
      .flush({ code: 'catalog.product_not_found' }, { status: 404, statusText: 'Not Found' });
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('h1'))).toBe('Product not found');
    expect(TestBed.inject(Title).getTitle()).toBe('Product not found · PC Parts Store');
  });
});
