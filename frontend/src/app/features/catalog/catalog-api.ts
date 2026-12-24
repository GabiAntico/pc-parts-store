import { Money } from '../../shared/money';

/** The catalog API's bodies (backend: catalog/web). */

export interface Category {
  readonly slug: string;
  readonly name: string;
}

export interface Spec {
  readonly name: string;
  readonly value: string;
}

export interface ProductSummary {
  readonly slug: string;
  readonly name: string;
  readonly brand: string;
  readonly category: Category;
  readonly price: Money;
  readonly stock: number;
  readonly highlights: readonly Spec[];
}

export interface Product {
  readonly slug: string;
  readonly name: string;
  readonly brand: string;
  readonly category: Category;
  readonly description: string;
  readonly price: Money;
  readonly stock: number;
  readonly specs: readonly Spec[];
}

/** {@code page} counts from 0, as the API does; the page's address counts from 1. */
export interface ProductPage {
  readonly items: readonly ProductSummary[];
  readonly page: number;
  readonly size: number;
  readonly totalItems: number;
  readonly totalPages: number;
}

export const SORTS = [
  { value: 'brand', label: 'Brand' },
  { value: 'price-asc', label: 'Price: low to high' },
  { value: 'price-desc', label: 'Price: high to low' },
] as const;

export type Sort = (typeof SORTS)[number]['value'];

export const PAGE_SIZE = 12;

export function isSort(value: string | undefined): value is Sort {
  return SORTS.some((sort) => sort.value === value);
}

/** What the stock tells a customer: few units left is worth knowing before checkout. */
export function stockLabel(stock: number): string {
  if (stock <= 0) {
    return 'Out of stock';
  }
  return stock <= 3 ? `Only ${stock} left` : 'In stock';
}
