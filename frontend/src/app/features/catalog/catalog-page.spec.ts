import { provideHttpClient } from '@angular/common/http';
import { ViewportScroller } from '@angular/common';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import {
  NavigationEnd,
  provideRouter,
  Router,
  Scroll,
  TitleStrategy,
  withComponentInputBinding,
} from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject } from 'rxjs';
import { routes } from '../../app.routes';
import { Language } from '../../shared/language/language';
import { StoreTitleStrategy } from '../../shared/store-title-strategy';
import { CATEGORIES, page, summary } from './catalog-testing';

describe('CatalogPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: TitleStrategy, useClass: StoreTitleStrategy },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function open(url: string) {
    const harness = await RouterTestingHarness.create(url);
    TestBed.tick();
    return harness;
  }

  function answerCategories() {
    http.expectOne('/api/v1/categories').flush(CATEGORIES);
  }

  const text = (element: Element | null | undefined) =>
    (element?.textContent ?? '').replace(/\s+/g, ' ').trim();

  it('shows the first page of every product, with the categories to choose from', async () => {
    const harness = await open('/');
    answerCategories();
    const request = http.expectOne((r) => r.url === '/api/v1/products');
    expect(request.request.params.toString()).toBe('sort=brand&page=0&size=12');
    request.flush(
      page([summary(), summary({ slug: 'gpu', name: 'RTX 5070', stock: 0 })], { totalItems: 2 }),
    );
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('All components');
    expect(text(view.querySelector('#catalog-heading + p'))).toBe('2 products');
    expect([...view.querySelectorAll('nav[aria-label="Categories"] a')].map(text)).toEqual([
      'All components',
      'Processors',
      'Graphics cards',
    ]);
    const cards = [...view.querySelectorAll('app-product-card')];
    expect(cards).toHaveLength(2);
    expect(text(cards[0])).toContain('Ryzen 7 9800X3D');
    expect(text(cards[0])).toContain('ARS 899,999.00');
    expect(text(cards[0])).toContain('AM5');
    expect(text(cards[1])).toContain('Out of stock');
    expect(cards[0].querySelector('a')?.getAttribute('href')).toBe('/products/amd-ryzen-7-9800x3d');
  });

  it('reads the category, the order and the page from the address', async () => {
    const harness = await open('/?category=graphics-cards&sort=price-desc&page=2');
    answerCategories();
    const request = http.expectOne((r) => r.url === '/api/v1/products');
    expect(request.request.params.toString()).toBe(
      'category=graphics-cards&sort=price-desc&page=1&size=12',
    );
    request.flush(page([summary()], { page: 1, totalItems: 13, totalPages: 2 }));
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('Graphics cards');
    expect(TestBed.inject(Title).getTitle()).toBe('Graphics cards · PC Parts Store');
    expect(view.querySelector('[aria-current="page"]')?.textContent).toContain('Graphics cards');
    expect((view.querySelector('select') as HTMLSelectElement).value).toBe('price-desc');
    expect(text(view.querySelector('nav[aria-label="Pages"]'))).toContain('Page 2 of 2');
    expect(view.querySelector('a[rel="prev"]')?.getAttribute('href')).toBe(
      '/?category=graphics-cards&sort=price-desc&page=1',
    );
    expect(view.querySelector('a[rel="next"]')).toBeNull();
  });

  it('starts again from the first page when the order changes', async () => {
    const harness = await open('/?category=processors&page=3');
    answerCategories();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    const select = harness.routeNativeElement!.querySelector('select') as HTMLSelectElement;
    select.value = 'price-asc';
    select.dispatchEvent(new Event('change'));

    const router = TestBed.inject(Router);
    await vi.waitFor(() => expect(router.url).toBe('/?category=processors&sort=price-asc'));
    TestBed.tick();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
  });

  it('treats a page that is not a number as the first one', async () => {
    await open('/?page=abc&sort=cheapest');
    answerCategories();
    const request = http.expectOne((r) => r.url === '/api/v1/products');
    expect(request.request.params.toString()).toBe('sort=brand&page=0&size=12');
    request.flush(page([]));
  });

  it('says when a category does not exist', async () => {
    const harness = await open('/?category=toasters');
    answerCategories();
    http
      .expectOne((r) => r.url === '/api/v1/products')
      .flush({ code: 'catalog.category_not_found' }, { status: 404, statusText: 'Not Found' });
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement!.querySelector('[role="alert"]'))).toContain(
      'There is no such category.',
    );
  });

  it('offers to try again when the catalog cannot be loaded', async () => {
    const harness = await open('/');
    answerCategories();
    http
      .expectOne((r) => r.url === '/api/v1/products')
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    await harness.fixture.whenStable();
    const alert = harness.routeNativeElement!.querySelector('[role="alert"]')!;
    expect(text(alert)).toContain('The catalog could not be loaded.');

    alert.querySelector('button')!.click();
    TestBed.tick();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    expect(harness.routeNativeElement!.querySelectorAll('app-product-card')).toHaveLength(1);
  });

  it('asks again in Spanish when the language changes, and says everything in it', async () => {
    const harness = await open('/?category=processors');
    answerCategories();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    TestBed.inject(Language).current.set('es');
    TestBed.tick();
    const categories = http.expectOne('/api/v1/categories');
    const products = http.expectOne((r) => r.url === '/api/v1/products');
    expect(categories.request.headers.get('Accept-Language')).toBe('es');
    expect(products.request.headers.get('Accept-Language')).toBe('es');
    categories.flush([{ slug: 'processors', name: 'Procesadores' }]);
    products.flush(page([summary({ stock: 2 })]));
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('Procesadores');
    expect(text(view.querySelector('#catalog-heading + p'))).toBe('1 producto');
    expect([...view.querySelectorAll('nav a')].map(text)).toEqual([
      'Todos los componentes',
      'Procesadores',
    ]);
    expect([...view.querySelectorAll('option')].map(text)).toEqual([
      'Marca',
      'Precio: de menor a mayor',
      'Precio: de mayor a menor',
    ]);
    expect(text(view.querySelector('app-stock-badge'))).toBe('Quedan 2');
    expect(TestBed.inject(Title).getTitle()).toBe('Procesadores · PC Parts Store');
  });

  it('keeps its title when only the order of the list changes', async () => {
    const harness = await open('/?category=processors');
    answerCategories();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    const sorted = TestBed.inject(Router).navigateByUrl('/?category=processors&sort=price-asc');
    await sorted;
    TestBed.tick();
    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    expect(TestBed.inject(Title).getTitle()).toBe('Processors · PC Parts Store');
  });

  it('returns to where the list was once its products are back', async () => {
    const scroll = vi
      .spyOn(TestBed.inject(ViewportScroller), 'scrollToPosition')
      .mockImplementation(() => undefined);
    const harness = await open('/');
    answerCategories();
    // What the router says after the browser's back button; only a bootstrapped application says it by itself.
    const events = TestBed.inject(Router).events as Subject<unknown>;
    events.next(new Scroll(new NavigationEnd(1, '/', '/'), [0, 516], null));
    TestBed.tick();
    expect(scroll).not.toHaveBeenCalled();

    http.expectOne((r) => r.url === '/api/v1/products').flush(page([summary()]));
    await harness.fixture.whenStable();

    expect(scroll).toHaveBeenCalledExactlyOnceWith([0, 516]);
  });
});
