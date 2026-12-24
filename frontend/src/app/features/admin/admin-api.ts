import { Money } from '../../shared/money';
import { Order, OrderStatus } from '../checkout/order-api';

/** The back office API's bodies (backend: admin/web, order/web/BackOfficeOrderController). */

export const ADMIN_URL = '/api/v1/admin';
export const SESSION_URL = `${ADMIN_URL}/session`;
export const ADMIN_ORDERS_URL = `${ADMIN_URL}/orders`;

export interface Session {
  readonly username: string;
}

/** The problem codes of the sign-in (D-022). */
export const INVALID_CREDENTIALS = 'admin.invalid_credentials';
export const TOO_MANY_ATTEMPTS = 'admin.too_many_attempts';
export const NOT_CONFIGURED = 'admin.not_configured';

/** The problem code of a refund whose id was already used with another amount (D-023). */
export const REFUND_EXISTS = 'order.refund_exists';

export interface OrderItem {
  readonly id: string;
  readonly number: string;
  readonly status: OrderStatus;
  readonly customerName: string;
  readonly units: number;
  readonly total: Money;
  readonly refunded: Money;
  /** Whether its payment may hold money the order does not account for (D-024). */
  readonly conflict: boolean;
  readonly createdAt: string;
}

/** `page` counts from 0, as the API does; the page's address counts from 1. */
export interface OrderList {
  readonly items: readonly OrderItem[];
  readonly page: number;
  readonly size: number;
  readonly totalItems: number;
  readonly totalPages: number;
}

export type OrderAction = 'ship' | 'cancel' | 'refund' | 'release';

export interface AdminOrder {
  readonly order: Order;
  readonly paymentId: string | null;
  /** What is left to give back; zero until the order ships. */
  readonly refundable: Money;
  readonly conflictPaymentId: string | null;
  /** What can be done with the order now: the backend decides it. */
  readonly actions: readonly OrderAction[];
  readonly updatedAt: string;
}

export const STATUS_LABELS: Readonly<Record<OrderStatus, string>> = {
  awaiting_payment: 'Awaiting payment',
  payment_pending: 'Payment pending',
  paid: 'Paid',
  payment_failed: 'Payment failed',
  shipped: 'Shipped',
  cancelled: 'Cancelled',
  partially_refunded: 'Partially refunded',
  refunded: 'Refunded',
};

/** The filters of the order list: a status, or the orders whose payment may hold money to release. */
export type OrderFilter = OrderStatus | 'conflict';

export const FILTERS: readonly { readonly value: OrderFilter; readonly label: string }[] = [
  ...(Object.keys(STATUS_LABELS) as OrderStatus[]).map((value) => ({
    value,
    label: STATUS_LABELS[value],
  })),
  { value: 'conflict', label: 'Money to release' },
];

export function isFilter(value: string | undefined): value is OrderFilter {
  return FILTERS.some((filter) => filter.value === value);
}
