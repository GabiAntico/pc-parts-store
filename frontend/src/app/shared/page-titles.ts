import { defineTexts } from './language/language';

/** The titles of the pages that have a fixed one: a route's `title` is its key here. */
export const PAGE_TITLES = defineTexts({
  en: {
    cart: 'Cart',
    checkout: 'Checkout',
    'admin-sign-in': 'Sign in to the back office',
    'admin-orders': 'Orders, back office',
    'not-found': 'Page not found',
  },
  es: {
    cart: 'Carrito',
    checkout: 'Finalizar compra',
    'admin-sign-in': 'Ingresar a la administración',
    'admin-orders': 'Pedidos, administración',
    'not-found': 'Página no encontrada',
  },
});

export type PageTitleKey = keyof (typeof PAGE_TITLES)['en'];
