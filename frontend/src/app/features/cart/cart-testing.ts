import { CartQuote, QuotedLine } from './cart-api';

/** Bodies the cart API could send, for the tests. */

export function line(overrides: Partial<QuotedLine> = {}): QuotedLine {
  return {
    slug: 'amd-ryzen-7-9800x3d',
    product: {
      slug: 'amd-ryzen-7-9800x3d',
      name: 'Ryzen 7 9800X3D',
      brand: 'AMD',
      price: { amount: 89999900, currency: 'ARS' },
      stock: 7,
    },
    quantity: 1,
    status: 'available',
    total: { amount: 89999900, currency: 'ARS' },
    ...overrides,
  };
}

export function quote(lines: QuotedLine[], overrides: Partial<CartQuote> = {}): CartQuote {
  const available = lines.filter((each) => each.status === 'available');
  return {
    lines,
    total: {
      amount: available.reduce((sum, each) => sum + (each.total?.amount ?? 0), 0),
      currency: 'ARS',
    },
    itemCount: available.reduce((sum, each) => sum + each.quantity, 0),
    ready: lines.length > 0 && available.length === lines.length,
    ...overrides,
  };
}
