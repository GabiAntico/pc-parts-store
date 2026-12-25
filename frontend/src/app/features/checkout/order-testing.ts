import { Order, TestCard } from './order-api';

/** Bodies the orders API could send, for the tests. */

export const ORDER_ID = '0b6f5c1e-8c1f-4f57-9d1a-3a7e2c9b1d10';

export function order(overrides: Partial<Order> = {}): Order {
  return {
    id: ORDER_ID,
    number: 'PCPS-001042',
    status: 'paid',
    customer: { name: 'Ada Lovelace', email: 'ada@example.com' },
    shippingAddress: {
      line1: 'Av. Colón 1234',
      line2: 'Piso 3',
      city: 'Córdoba',
      province: 'Córdoba',
      postalCode: 'X5000ABC',
    },
    lines: [
      {
        slug: 'amd-ryzen-7-9800x3d',
        name: 'Ryzen 7 9800X3D',
        brand: 'AMD',
        unitPrice: { amount: 89999900, currency: 'ARS' },
        quantity: 2,
        total: { amount: 179999800, currency: 'ARS' },
      },
    ],
    total: { amount: 179999800, currency: 'ARS' },
    refunded: { amount: 0, currency: 'ARS' },
    testCard: { id: 'approved', label: 'Approved' },
    mercadoPago: null,
    payment: { status: 'authorized', reason: null },
    createdAt: '2026-12-24T12:00:00Z',
    ...overrides,
  };
}

export const TEST_CARDS: TestCard[] = [
  { id: 'approved', label: 'Approved', description: 'The payment is authorized.' },
  {
    id: 'insufficient-funds',
    label: 'Insufficient funds',
    description: 'The card is declined for insufficient funds.',
  },
  { id: 'timeout', label: 'Timeout', description: 'The processor does not answer in time.' },
];
