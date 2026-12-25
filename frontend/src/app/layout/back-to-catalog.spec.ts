import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { BackToCatalog } from './back-to-catalog';

@Component({ template: '' })
class AnyPage {}

describe('BackToCatalog', () => {
  async function start() {
    TestBed.configureTestingModule({
      providers: [provideRouter([{ path: '**', component: AnyPage }])],
    });
    const fixture = TestBed.createComponent(BackToCatalog);
    const router = TestBed.inject(Router);
    return {
      open: async (url: string) => {
        await router.navigateByUrl(url);
        await fixture.whenStable();
      },
      link: () => (fixture.nativeElement as HTMLElement).querySelector('a'),
    };
  }

  it('is on every page but the catalog', async () => {
    const { open, link } = await start();

    for (const url of ['/', '/?category=memory&page=2']) {
      await open(url);
      expect(link(), url).toBeNull();
    }
    for (const url of ['/products/x', '/cart', '/checkout', '/orders/1', '/admin/orders', '/no']) {
      await open(url);
      expect(link()?.textContent?.trim(), url).toBe('Back to the catalog');
    }
  });

  it('returns to the list as the customer left it, however many pages later', async () => {
    const { open, link } = await start();
    await open('/?category=memory&sort=price-asc&page=2');
    await open('/products/kingston-fury-beast-32gb-ddr5-6000');
    await open('/cart');

    expect(link()?.getAttribute('href')).toBe('/?category=memory&sort=price-asc&page=2');
  });

  it('opens the whole catalog for whoever arrived straight at another page', async () => {
    const { open, link } = await start();
    await open('/products/kingston-nv3-1tb');

    expect(link()?.getAttribute('href')).toBe('/');
  });
});
