import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { product } from './catalog-testing';

describe('ProductPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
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
    expect(text(view.querySelector('aside'))).toContain('$ 899.999,00');
    expect(text(view.querySelector('aside'))).toContain('Only 2 left');
    expect([...view.querySelectorAll('dt')].map(text)).toEqual(['Cores', 'Socket', 'Power']);
    expect(text(view.querySelector('nav[aria-label="Breadcrumb"]'))).toContain('Processors');
    expect(TestBed.inject(Title).getTitle()).toBe('Ryzen 7 9800X3D · PC Parts Store');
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
