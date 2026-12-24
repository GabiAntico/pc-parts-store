import { Money } from '../../shared/money';
import { CartLine } from './cart';

/** The cart API's bodies (backend: cart/web/CartController). */

export const QUOTE_URL = '/api/v1/cart/quote';

export type LineStatus = 'available' | 'not_enough_stock' | 'out_of_stock' | 'not_found';

export interface QuotedProduct {
  readonly slug: string;
  readonly name: string;
  readonly brand: string;
  readonly price: Money;
  readonly stock: number;
}

export interface QuotedLine {
  readonly slug: string;
  /** Null when the product is no longer in the catalog. */
  readonly product: QuotedProduct | null;
  readonly quantity: number;
  readonly status: LineStatus;
  /** Null unless the line is available. */
  readonly total: Money | null;
}

export interface CartQuote {
  readonly lines: readonly QuotedLine[];
  /** The available lines' total. */
  readonly total: Money;
  readonly itemCount: number;
  /** True when every line can be bought as it is. */
  readonly ready: boolean;
}

export interface QuoteRequest {
  readonly lines: readonly CartLine[];
}
