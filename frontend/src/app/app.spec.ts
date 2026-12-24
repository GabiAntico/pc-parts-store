import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { App } from './app';
import { routes } from './app.routes';
import { Cart } from './features/cart/cart';
import { StoreTitleStrategy } from './shared/store-title-strategy';

describe('App', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: TitleStrategy, useClass: StoreTitleStrategy },
      ],
    });
  });

  it('has the header, a skip link to the content and the footer', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('header a[href="/"]')?.textContent).toContain('PC Parts Store');
    expect(page.querySelector('a[href="#main"]')?.textContent).toContain('Skip to content');
    expect(page.querySelector('main#main')).not.toBeNull();
    expect(page.querySelector('footer')?.textContent).toContain('test mode');
  });

  it('links to the cart and says how many items it holds', async () => {
    localStorage.clear();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const link = (fixture.nativeElement as HTMLElement).querySelector('header a[href="/cart"]')!;
    expect(link.getAttribute('aria-label')).toBe('Cart, empty');

    TestBed.inject(Cart).add('amd-ryzen-7-9800x3d', 3);
    await fixture.whenStable();

    expect(link.getAttribute('aria-label')).toBe('Cart, 3 items');
    expect(link.textContent?.trim()).toBe('3');
  });

  it('shows the catalog at the root, titled with the store name', async () => {
    const harness = await RouterTestingHarness.create('/');

    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain(
      'All components',
    );
    expect(TestBed.inject(Title).getTitle()).toBe('PC Parts Store');
  });

  it('shows "page not found" for an unknown address', async () => {
    const harness = await RouterTestingHarness.create('/no-such-page');

    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain(
      'Page not found',
    );
    expect(TestBed.inject(Title).getTitle()).toBe('Page not found · PC Parts Store');
  });
});
