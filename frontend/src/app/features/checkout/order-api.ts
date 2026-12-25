import { Money } from '../../shared/money';
import { CartLine } from '../cart/cart';

/** The orders API's bodies (backend: order/web/OrderController and payment/web). */

export const ORDERS_URL = '/api/v1/orders';
export const TEST_CARDS_URL = '/api/v1/test-cards';
export const PAYMENT_OPTIONS_URL = '/api/v1/payment-options';

/** A card of the orchestrator's test processors (D-011). */
export interface TestCard {
  readonly id: string;
  readonly label: string;
  readonly description: string;
}

/** What else the store takes: Mercado Pago's cards, when it has a public key for its form (D-031). */
export interface PaymentOptions {
  readonly mercadoPago: { readonly publicKey: string } | null;
}

/** A card entered in Mercado Pago's form: its brand, such as visa, and the one-use token that stands for it. */
export interface MercadoPagoCard {
  readonly brand: string;
  readonly token: string;
}

export interface Customer {
  readonly name: string;
  readonly email: string;
}

export interface ShippingAddress {
  readonly line1: string;
  readonly line2: string | null;
  readonly city: string;
  readonly province: string;
  readonly postalCode: string;
}

/** One card, of either kind. */
export type ChosenCard = { readonly testCard: string } | { readonly mercadoPago: MercadoPagoCard };

export type PlaceOrderRequest = ChosenCard & {
  readonly customer: Customer;
  readonly shippingAddress: ShippingAddress;
  readonly lines: readonly CartLine[];
};

export const ORDER_STATUSES = [
  'awaiting_payment',
  'payment_pending',
  'paid',
  'payment_failed',
  'shipped',
  'cancelled',
  'partially_refunded',
  'refunded',
] as const;

export type OrderStatus = (typeof ORDER_STATUSES)[number];

export interface OrderLine {
  readonly slug: string;
  readonly name: string;
  readonly brand: string;
  readonly unitPrice: Money;
  readonly quantity: number;
  readonly total: Money;
}

export interface Order {
  readonly id: string;
  /** For people, such as PCPS-001001. */
  readonly number: string;
  readonly status: OrderStatus;
  readonly customer: Customer;
  readonly shippingAddress: ShippingAddress;
  readonly lines: readonly OrderLine[];
  readonly total: Money;
  /** Everything given back so far. */
  readonly refunded: Money;
  readonly testCard: { readonly id: string; readonly label: string } | null;
  /** The card from Mercado Pago's form, by its brand; null when it is a test card. */
  readonly mercadoPago: { readonly brand: string } | null;
  /**
   * Null until the orchestrator answers. Its status is the payment's (authorized, declined, failed, unknown…),
   * or refused when the orchestrator created none.
   */
  readonly payment: { readonly status: string; readonly reason: string | null } | null;
  readonly createdAt: string;
}

/** The problem codes the checkout answers with (D-019). */
export const CART_NOT_READY = 'checkout.cart_not_ready';
export const ORDER_EXISTS = 'checkout.order_exists';
export const PAYMENTS_UNAVAILABLE = 'checkout.payments_unavailable';

/** The 24 jurisdictions of Argentina, for the address. */
export const PROVINCES = [
  'Buenos Aires',
  'Catamarca',
  'Chaco',
  'Chubut',
  'Ciudad Autónoma de Buenos Aires',
  'Córdoba',
  'Corrientes',
  'Entre Ríos',
  'Formosa',
  'Jujuy',
  'La Pampa',
  'La Rioja',
  'Mendoza',
  'Misiones',
  'Neuquén',
  'Río Negro',
  'Salta',
  'San Juan',
  'San Luis',
  'Santa Cruz',
  'Santa Fe',
  'Santiago del Estero',
  'Tierra del Fuego',
  'Tucumán',
] as const;

/** The old four digits, or the CPA, such as X5000ABC (the backend's rule). */
export const POSTAL_CODE = /^\s*(\d{4}|[A-Za-z]\d{4}[A-Za-z]{3})\s*$/;
