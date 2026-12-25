import { Routes } from '@angular/router';
import { whenSignedIn, whenSignedOut } from './features/admin/admin-session';
import { PageTitleKey } from './shared/page-titles';

const title = (key: PageTitleKey) => key;

/** A fixed title is a key of PAGE_TITLES; a page without one here sets its own, from its data. */
export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./features/catalog/catalog-page').then((m) => m.CatalogPage),
  },
  {
    path: 'products/:slug',
    loadComponent: () => import('./features/catalog/product-page').then((m) => m.ProductPage),
  },
  {
    path: 'cart',
    title: title('cart'),
    loadComponent: () => import('./features/cart/cart-page').then((m) => m.CartPage),
  },
  {
    path: 'checkout',
    title: title('checkout'),
    loadComponent: () => import('./features/checkout/checkout-page').then((m) => m.CheckoutPage),
  },
  {
    path: 'orders/:id',
    loadComponent: () => import('./features/checkout/order-page').then((m) => m.OrderPage),
  },
  {
    path: 'admin/sign-in',
    title: title('admin-sign-in'),
    canActivate: [whenSignedOut],
    loadComponent: () => import('./features/admin/sign-in-page').then((m) => m.SignInPage),
  },
  {
    path: 'admin',
    canActivate: [whenSignedIn],
    loadComponent: () => import('./features/admin/admin-shell').then((m) => m.AdminShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'orders' },
      {
        path: 'orders',
        title: title('admin-orders'),
        loadComponent: () => import('./features/admin/orders-page').then((m) => m.OrdersPage),
      },
      {
        path: 'orders/:id',
        loadComponent: () =>
          import('./features/admin/order-detail-page').then((m) => m.OrderDetailPage),
      },
    ],
  },
  {
    path: '**',
    title: title('not-found'),
    loadComponent: () => import('./features/not-found/not-found-page').then((m) => m.NotFoundPage),
  },
];
