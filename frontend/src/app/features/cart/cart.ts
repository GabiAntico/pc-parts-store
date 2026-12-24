import { computed, DestroyRef, DOCUMENT, effect, inject, Injectable, signal } from '@angular/core';

/** A product, by slug, and how many units of it the visitor wants. */
export interface CartLine {
  readonly product: string;
  readonly quantity: number;
}

/** The backend's limits (cart/domain/CartLine, cart/web/CartController). */
export const MAX_QUANTITY = 10;
export const MAX_LINES = 50;
export const MAX_SLUG_LENGTH = 120;

const STORAGE_KEY = 'cart';

/**
 * The visitor's cart, kept in localStorage: no account, and it survives reloads and new tabs. It holds only
 * slugs and quantities; prices and stock always come from the backend's quote (docs/PRODUCT.md).
 */
@Injectable({ providedIn: 'root' })
export class Cart {
  private readonly window = inject(DOCUMENT).defaultView;
  private readonly storage = this.window?.localStorage;

  readonly lines = signal<readonly CartLine[]>(this.stored());

  /** How many units the cart holds. */
  readonly count = computed(() => this.lines().reduce((sum, line) => sum + line.quantity, 0));

  constructor() {
    effect(() => {
      const lines = this.lines();
      try {
        if (lines.length === 0) {
          this.storage?.removeItem(STORAGE_KEY);
        } else {
          this.storage?.setItem(STORAGE_KEY, JSON.stringify(lines));
        }
      } catch {
        // Storage can be unavailable (private mode, blocked cookies): the cart then lasts the visit.
      }
    });

    // Another tab changed the cart: show the same one here.
    const onStorage = (event: StorageEvent) => {
      if (event.key === STORAGE_KEY || event.key === null) {
        this.lines.set(this.stored());
      }
    };
    this.window?.addEventListener('storage', onStorage);
    inject(DestroyRef).onDestroy(() => this.window?.removeEventListener('storage', onStorage));
  }

  quantity(product: string): number {
    return this.lines().find((line) => line.product === product)?.quantity ?? 0;
  }

  /** Adds units of a product, up to {@link MAX_QUANTITY}. */
  add(product: string, quantity = 1): void {
    const current = this.quantity(product);
    if (current > 0) {
      this.setQuantity(product, current + quantity);
    } else if (this.lines().length < MAX_LINES) {
      this.lines.update((lines) => [...lines, { product, quantity: clamp(quantity) }]);
    }
  }

  /** Sets how many units of a product the cart holds, from 1 to {@link MAX_QUANTITY}. */
  setQuantity(product: string, quantity: number): void {
    this.lines.update((lines) =>
      lines.map((line) =>
        line.product === product ? { product, quantity: clamp(quantity) } : line,
      ),
    );
  }

  remove(product: string): void {
    this.lines.update((lines) => lines.filter((line) => line.product !== product));
  }

  clear(): void {
    this.lines.set([]);
  }

  /** What localStorage holds, if it is a cart: anything else (an old format, a hand edit) is dropped. */
  private stored(): readonly CartLine[] {
    try {
      const value: unknown = JSON.parse(this.storage?.getItem(STORAGE_KEY) ?? '[]');
      if (!Array.isArray(value)) {
        return [];
      }
      const lines = new Map<string, CartLine>();
      for (const item of value as unknown[]) {
        if (isLine(item) && !lines.has(item.product) && lines.size < MAX_LINES) {
          lines.set(item.product, { product: item.product, quantity: item.quantity });
        }
      }
      return [...lines.values()];
    } catch {
      return [];
    }
  }
}

function clamp(quantity: number): number {
  return Math.min(MAX_QUANTITY, Math.max(1, Math.trunc(quantity)));
}

function isLine(item: unknown): item is CartLine {
  const line = item as Partial<CartLine> | null;
  return (
    typeof line?.product === 'string' &&
    line.product.length > 0 &&
    line.product.length <= MAX_SLUG_LENGTH &&
    Number.isInteger(line.quantity) &&
    line.quantity! >= 1 &&
    line.quantity! <= MAX_QUANTITY
  );
}
