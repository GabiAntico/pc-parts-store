import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Language } from '../../shared/language/language';
import { ORDER_ID } from '../checkout/order-testing';
import { ADMIN_ORDERS_URL } from './admin-api';
import { configureBackOffice, item, list, openAs, text } from './admin-testing';

describe('OrdersPage', () => {
  let http: HttpTestingController;

  beforeEach(() => (http = configureBackOffice()));
  afterEach(() => http.verify());

  const request = () => http.expectOne((each) => each.url === ADMIN_ORDERS_URL);

  it('lists the orders, with what was refunded and the money to release', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders');
    const sent = request();
    expect(sent.request.params.toString()).toBe('page=0');
    sent.flush(
      list([
        item({ status: 'partially_refunded', refunded: { amount: 1000000, currency: 'ARS' } }),
        item({ id: 'other', number: 'PCPS-001041', status: 'payment_failed', conflict: true }),
      ]),
    );
    await harness.fixture.whenStable();

    const rows = [...harness.routeNativeElement!.querySelectorAll('tbody tr')];
    const cells = (row: Element) => [...row.children].map(text);
    expect(cells(rows[0])).toEqual([
      'PCPS-001042',
      'Partially refunded',
      'ARS 1,799,998.00 ARS 10,000.00 refunded',
      'Ada Lovelace',
      '2',
      expect.stringContaining('24 Dec 2026'),
    ]);
    expect(rows[0].querySelector('a')!.getAttribute('href')).toBe(`/admin/orders/${ORDER_ID}`);
    expect(cells(rows[1])[1]).toMatch(/^Payment failed ?Money to release$/);
    expect(cells(rows[1])[2]).toBe('ARS 1,799,998.00');
    expect(text(harness.routeNativeElement)).toContain('2 orders');
  });

  it.each([
    ['show=shipped&page=3', 'status=shipped&page=2'],
    ['show=conflict', 'conflict=true&page=0'],
    ['show=nonsense&page=-4', 'page=0'],
  ])('reads the filter and the page from the address: %s', async (address, params) => {
    await openAs(http, 'admin', `/admin/orders?${address}`);
    const sent = request();
    expect(sent.request.params.toString()).toBe(params);
    sent.flush(list([]));
  });

  it('filters from the first page, and keeps the filter from page to page', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders?page=2');
    request().flush(list([item()], { page: 1, totalItems: 41, totalPages: 3 }));
    await harness.fixture.whenStable();

    const select = harness.routeNativeElement!.querySelector('select')!;
    select.value = 'paid';
    select.dispatchEvent(new Event('change'));
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/admin/orders?show=paid'));
    TestBed.tick();
    request().flush(list([item()], { totalItems: 21, totalPages: 2 }));
    await harness.fixture.whenStable();

    expect(harness.routeNativeElement!.querySelector('a[rel="next"]')!.getAttribute('href')).toBe(
      '/admin/orders?show=paid&page=2',
    );
    expect(harness.routeNativeElement!.querySelector('a[rel="prev"]')).toBeNull();
  });

  it('says when there are no orders and when they could not be loaded', async () => {
    const harness = await openAs(http, 'admin', '/admin/orders');
    request().flush(null, { status: 503, statusText: 'Unavailable' });
    await harness.fixture.whenStable();
    const alert = harness.routeNativeElement!.querySelector('[role="alert"]')!;
    expect(text(alert)).toContain('The orders could not be loaded.');

    alert.querySelector('button')!.click();
    TestBed.tick();
    request().flush(list([]));
    await harness.fixture.whenStable();

    expect(text(harness.routeNativeElement)).toContain('There are no orders here.');
  });

  it('shows the orders in Spanish, with the same addresses for its filters', async () => {
    TestBed.inject(Language).current.set('es');
    const harness = await openAs(http, 'admin', '/admin/orders?show=conflict');
    request().flush(
      list([
        item({
          status: 'partially_refunded',
          refunded: { amount: 1000000, currency: 'ARS' },
          conflict: true,
        }),
      ]),
    );
    await harness.fixture.whenStable();
    const view = harness.routeNativeElement!;

    expect(text(view.querySelector('h1'))).toBe('Pedidos');
    expect(text(view)).toContain('1 pedido');
    const options = [...view.querySelectorAll('option')];
    expect(options[0].value).toBe('');
    expect(text(options[0])).toBe('Todos los pedidos');
    expect(options.at(-1)!.value).toBe('conflict');
    expect(options.at(-1)!.selected).toBe(true);
    expect(text(options.at(-1)!)).toBe('Dinero para liberar');
    const cells = [...view.querySelector('tbody tr')!.children].map(text);
    expect(cells[1]).toMatch(/^Reembolsado en parte ?Dinero para liberar$/);
    expect(cells[2]).toMatch(/reembolsados$/);
    expect(text(view.querySelector('app-admin-shell, nav'))).toContain('Administración');
  });
});
