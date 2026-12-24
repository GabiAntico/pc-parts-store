import { Category, Product, ProductPage, ProductSummary } from './catalog-api';

/** Bodies the catalog API could send, for the tests. */

export const CATEGORIES: Category[] = [
  { slug: 'processors', name: 'Processors' },
  { slug: 'graphics-cards', name: 'Graphics cards' },
];

export function summary(overrides: Partial<ProductSummary> = {}): ProductSummary {
  return {
    slug: 'amd-ryzen-7-9800x3d',
    name: 'Ryzen 7 9800X3D',
    brand: 'AMD',
    category: CATEGORIES[0],
    price: { amount: 89999900, currency: 'ARS' },
    stock: 7,
    highlights: [
      { name: 'Cores', value: '8 cores / 16 threads' },
      { name: 'Socket', value: 'AM5' },
    ],
    ...overrides,
  };
}

export function page(items: ProductSummary[], overrides: Partial<ProductPage> = {}): ProductPage {
  return { items, page: 0, size: 12, totalItems: items.length, totalPages: 1, ...overrides };
}

export function product(overrides: Partial<Product> = {}): Product {
  return {
    slug: 'amd-ryzen-7-9800x3d',
    name: 'Ryzen 7 9800X3D',
    brand: 'AMD',
    category: CATEGORIES[0],
    description: 'Eight Zen 5 cores with 3D V-Cache.',
    price: { amount: 89999900, currency: 'ARS' },
    stock: 7,
    specs: [
      { name: 'Cores', value: '8 cores / 16 threads' },
      { name: 'Socket', value: 'AM5' },
      { name: 'Power', value: '120 W' },
    ],
    ...overrides,
  };
}
