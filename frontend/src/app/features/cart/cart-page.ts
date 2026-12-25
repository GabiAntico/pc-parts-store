import { httpResource } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, linkedSignal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectTexts } from '../../shared/language/language';
import { MoneyPipe } from '../../shared/money';
import { Cart, MAX_QUANTITY } from './cart';
import { CartQuote, QUOTE_URL, QuotedLine, QuoteRequest } from './cart-api';
import { CART_TEXTS } from './cart-texts';

@Component({
  selector: 'app-cart-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MoneyPipe],
  template: `
    @let text = texts();
    <h1 class="text-3xl font-bold tracking-tight">{{ text.title }}</h1>

    @if (cart.lines().length === 0) {
      <section class="mt-6 max-w-xl">
        <p class="text-zinc-600 dark:text-zinc-400">{{ text.empty }}</p>
        <a
          routerLink="/"
          class="mt-6 inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700"
          >{{ text.browse }}</a
        >
      </section>
    } @else if (quote.error()) {
      <div
        role="alert"
        class="mt-6 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        @if (rejected()) {
          <p>
            {{ text.unreadable }}
          </p>
          <button type="button" class="mt-2 font-medium underline" (click)="cart.clear()">
            {{ text.emptyIt }}
          </button>
        } @else {
          <p>{{ text.pricesFailed }}</p>
          <button type="button" class="mt-2 font-medium underline" (click)="quote.reload()">
            {{ text.tryAgain }}
          </button>
        }
      </div>
    } @else if (shown(); as current) {
      <div
        class="mt-6 grid gap-8 lg:grid-cols-[1fr_20rem]"
        [attr.aria-busy]="quote.isLoading()"
        [class.opacity-60]="quote.isLoading()"
      >
        <ul
          [attr.aria-label]="text.products"
          class="divide-y divide-zinc-200 rounded-lg border border-zinc-200 bg-white dark:divide-zinc-800 dark:border-zinc-800 dark:bg-zinc-900"
        >
          @for (line of lines(); track line.slug) {
            @let name = line.product?.name ?? line.slug;
            <li class="flex flex-wrap items-start gap-4 p-4">
              <div class="min-w-0 flex-1 basis-56">
                @if (line.product; as product) {
                  <p
                    class="text-xs font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400"
                  >
                    {{ product.brand }}
                  </p>
                  <a
                    [routerLink]="['/products', line.slug]"
                    class="font-semibold hover:underline"
                    >{{ product.name }}</a
                  >
                  <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                    {{ product.price | money }} {{ text.each }}
                  </p>
                } @else {
                  <p class="font-semibold">{{ line.slug }}</p>
                }
                @switch (line.status) {
                  @case ('not_enough_stock') {
                    <p class="mt-2 text-sm font-medium text-amber-700 dark:text-amber-400">
                      {{ text.onlyLeft(line.product?.stock ?? 0) }}
                    </p>
                  }
                  @case ('out_of_stock') {
                    <p class="mt-2 text-sm font-medium text-amber-700 dark:text-amber-400">
                      {{ text.outOfStock }}
                    </p>
                  }
                  @case ('not_found') {
                    <p class="mt-2 text-sm font-medium text-amber-700 dark:text-amber-400">
                      {{ text.noLongerSold }}
                    </p>
                  }
                }
              </div>

              <div class="flex items-center gap-3">
                @if (line.product && line.product.stock > 0) {
                  <label class="sr-only" [for]="'quantity-' + line.slug">{{
                    text.quantityOf(name)
                  }}</label>
                  <select
                    [id]="'quantity-' + line.slug"
                    class="rounded-md border border-zinc-300 bg-white px-2 py-1.5 dark:border-zinc-700 dark:bg-zinc-900"
                    (change)="setQuantity(line.slug, $any($event.target).value)"
                  >
                    @for (option of quantities(line); track option) {
                      <option [value]="option" [selected]="option === cart.quantity(line.slug)">
                        {{ option }}
                      </option>
                    }
                  </select>
                }
                <button
                  type="button"
                  class="text-sm font-medium text-zinc-600 underline hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100"
                  [attr.aria-label]="text.removeProduct(name)"
                  (click)="cart.remove(line.slug)"
                >
                  {{ text.remove }}
                </button>
              </div>

              <p class="ml-auto w-32 text-right font-semibold">
                @if (line.total; as total) {
                  {{ total | money }}
                } @else {
                  <span class="text-sm font-normal text-zinc-500 dark:text-zinc-400">{{
                    text.notIncluded
                  }}</span>
                }
              </p>
            </li>
          }
        </ul>

        <aside
          aria-labelledby="summary-heading"
          class="h-fit rounded-lg border border-zinc-200 bg-white p-6 lg:sticky lg:top-22 dark:border-zinc-800 dark:bg-zinc-900"
        >
          <h2 id="summary-heading" class="text-lg font-semibold">{{ text.summary }}</h2>
          <p class="mt-4 flex justify-between text-sm text-zinc-600 dark:text-zinc-400">
            <span>{{ text.items(current.itemCount) }}</span>
          </p>
          <p class="mt-2 flex items-baseline justify-between">
            <span>{{ text.total }}</span>
            <span class="text-2xl font-bold" data-testid="cart-total">{{
              current.total | money
            }}</span>
          </p>
          <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            {{ text.priceNote }}
          </p>
          @if (!current.ready) {
            <p class="mt-4 text-sm font-medium text-amber-700 dark:text-amber-400" role="status">
              {{ text.notReady }}
            </p>
          } @else {
            <a
              routerLink="/checkout"
              class="mt-6 block rounded-md bg-brand-600 px-4 py-2.5 text-center font-medium text-white hover:bg-brand-700"
              >{{ text.checkout }}</a
            >
          }
        </aside>
      </div>
    } @else {
      <div [attr.aria-label]="text.loading" class="mt-6 space-y-4">
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
      </div>
    }
  `,
})
export class CartPage {
  protected readonly cart = inject(Cart);
  protected readonly texts = injectTexts(CART_TEXTS);

  /**
   * The backend prices the cart on every change: the browser never decides a price (docs/PRODUCT.md). It asks for no
   * language, because its answer has no texts: a product's name is its maker's, the same in all of them (D-029).
   */
  protected readonly quote = httpResource<CartQuote>(() => {
    const lines = this.cart.lines();
    if (lines.length === 0) {
      return undefined;
    }
    const body: QuoteRequest = { lines };
    return { url: QUOTE_URL, method: 'POST', body };
  });

  /** The backend refused the cart itself (400): trying again would not help, so the page offers to empty it. */
  protected readonly rejected = computed(
    () => (this.quote.error() as { status?: number } | undefined)?.status === 400,
  );

  /** The last quote stays on screen while the next one loads, so changing a quantity does not blank the page. */
  protected readonly shown = linkedSignal<CartQuote | undefined, CartQuote | undefined>({
    source: () => (this.quote.hasValue() ? this.quote.value() : undefined),
    computation: (value, previous) => value ?? previous?.value,
  });

  /** The quote's lines still in the cart: a removed line goes away before the new quote arrives. */
  protected readonly lines = computed(() => {
    const inCart = new Set(this.cart.lines().map((line) => line.product));
    return (this.shown()?.lines ?? []).filter((line) => inCart.has(line.slug));
  });

  /** From 1 to what the stock allows (at most 10); the current quantity stays choosable if it is above. */
  protected quantities(line: QuotedLine): number[] {
    const stock = line.product?.stock ?? 0;
    const most = Math.max(this.cart.quantity(line.slug), Math.min(MAX_QUANTITY, stock));
    return Array.from({ length: most }, (_, index) => index + 1);
  }

  protected setQuantity(product: string, value: string): void {
    this.cart.setQuantity(product, Number(value));
  }
}
