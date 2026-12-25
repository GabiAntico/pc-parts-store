import { httpResource } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { MoneyPipe } from '../../shared/money';
import { Cart, MAX_QUANTITY } from '../cart/cart';
import { pageTitle } from '../../shared/store-title-strategy';
import { Product } from './catalog-api';
import { StockBadge } from './stock-badge';

@Component({
  selector: 'app-product-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MoneyPipe, StockBadge],
  template: `
    @if (product.hasValue()) {
      @let item = product.value();
      <nav aria-label="Breadcrumb" class="text-sm text-zinc-600 dark:text-zinc-400">
        <ol class="flex flex-wrap gap-1">
          <li><a routerLink="/" class="hover:underline">Catalog</a> /</li>
          <li>
            <a
              routerLink="/"
              [queryParams]="{ category: item.category.slug }"
              class="hover:underline"
              >{{ item.category.name }}</a
            >
            /
          </li>
          <li aria-current="page" class="text-zinc-900 dark:text-zinc-100">{{ item.name }}</li>
        </ol>
      </nav>

      <article class="mt-6 grid gap-10 lg:grid-cols-[1fr_20rem]">
        <div>
          <p class="text-sm font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400">
            {{ item.brand }}
          </p>
          <h1 class="mt-1 text-3xl font-bold tracking-tight text-balance">{{ item.name }}</h1>
          <p class="mt-4 text-lg text-zinc-700 dark:text-zinc-300">{{ item.description }}</p>

          <h2 class="mt-10 text-xl font-semibold">Specifications</h2>
          <dl
            class="mt-4 divide-y divide-zinc-200 rounded-lg border border-zinc-200 bg-white dark:divide-zinc-800 dark:border-zinc-800 dark:bg-zinc-900"
          >
            @for (spec of item.specs; track spec.name) {
              <div class="grid grid-cols-[minmax(0,10rem)_1fr] gap-4 px-4 py-3 text-sm">
                <dt class="text-zinc-600 dark:text-zinc-400">{{ spec.name }}</dt>
                <dd class="font-medium">{{ spec.value }}</dd>
              </div>
            }
          </dl>
        </div>

        <aside
          class="h-fit rounded-lg border border-zinc-200 bg-white p-6 lg:sticky lg:top-22 dark:border-zinc-800 dark:bg-zinc-900"
        >
          <p class="text-3xl font-bold">{{ item.price | money }}</p>
          <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            Argentine pesos, taxes included
          </p>
          <div class="mt-4"><app-stock-badge [stock]="item.stock" /></div>
          @if (item.stock > 0) {
            @let canAdd = inCart() < limit(item);
            <button
              type="button"
              class="mt-6 w-full rounded-md bg-brand-600 px-4 py-2.5 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:bg-zinc-300 disabled:text-zinc-600 dark:disabled:bg-zinc-800 dark:disabled:text-zinc-400"
              [disabled]="!canAdd"
              (click)="addToCart()"
            >
              Add to cart
            </button>
            <p role="status" class="mt-3 text-sm text-zinc-600 dark:text-zinc-400">
              @if (inCart() > 0) {
                {{ inCartMessage(item) }}
                <a
                  routerLink="/cart"
                  class="font-medium text-brand-700 hover:underline dark:text-brand-400"
                  >View cart</a
                >
              }
            </p>
          }
        </aside>
      </article>
    } @else if (notFound()) {
      <section class="max-w-xl">
        <h1 class="text-3xl font-bold tracking-tight">Product not found</h1>
        <p class="mt-4 text-zinc-600 dark:text-zinc-400">
          This product is not in the catalog, or its address changed.
        </p>
        <a
          routerLink="/"
          class="mt-6 inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700"
          >Back to the catalog</a
        >
      </section>
    } @else if (product.error()) {
      <div
        role="alert"
        class="rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        <p>The product could not be loaded.</p>
        <button type="button" class="mt-2 font-medium underline" (click)="product.reload()">
          Try again
        </button>
      </div>
    } @else {
      <div aria-label="Loading the product" class="space-y-4">
        <div class="h-8 w-2/3 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
      </div>
    }
  `,
})
export class ProductPage {
  /** The product's slug, from the address (/products/:slug). */
  readonly slug = input.required<string>();

  private readonly title = inject(Title);
  private readonly cart = inject(Cart);

  /** How many units of this product the cart holds. */
  protected readonly inCart = computed(() => this.cart.quantity(this.slug()));

  protected readonly product = httpResource<Product>(
    () => `/api/v1/products/${encodeURIComponent(this.slug())}`,
  );

  protected readonly notFound = computed(
    () => (this.product.error() as { status?: number } | undefined)?.status === 404,
  );

  /** At most 10 units, and never more than the stock. */
  protected limit(product: Product): number {
    return Math.min(MAX_QUANTITY, product.stock);
  }

  protected inCartMessage(product: Product): string {
    const units = this.inCart();
    if (units > product.stock) {
      return `${units} in your cart, more than the ${product.stock} left.`;
    }
    return `${units} in your cart${units === this.limit(product) ? ', the most you can buy' : ''}.`;
  }

  protected addToCart(): void {
    this.cart.add(this.slug());
  }

  constructor() {
    effect(() => {
      if (this.product.hasValue()) {
        this.title.setTitle(pageTitle(this.product.value().name));
      } else if (this.notFound()) {
        this.title.setTitle(pageTitle('Product not found'));
      }
    });
  }
}
