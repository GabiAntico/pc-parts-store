import { HttpClient, httpResource } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DOCUMENT,
  effect,
  inject,
  InjectionToken,
  input,
  signal,
} from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { injectTexts, Language } from '../../shared/language/language';
import { MoneyPipe } from '../../shared/money';
import { pageTitle } from '../../shared/store-title-strategy';
import { Order, ORDERS_URL, OrderStatus } from './order-api';
import { ORDER_TEXTS } from './order-texts';

/** How the page follows an order that waits for its payment: every few seconds, for up to ten minutes. */
export interface OrderRefresh {
  readonly everyMs: number;
  readonly tries: number;
}

export const ORDER_REFRESH = new InjectionToken<OrderRefresh>('ORDER_REFRESH', {
  factory: () => ({ everyMs: 5_000, tries: 120 }),
});

/** The statuses the store changes by itself, when the orchestrator answers (D-021). */
const WAITING: ReadonlySet<OrderStatus> = new Set(['awaiting_payment', 'payment_pending']);

const button =
  'inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60';
const secondary = 'inline-block font-medium text-brand-700 underline dark:text-brand-400';

@Component({
  selector: 'app-order-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MoneyPipe],
  template: `
    @let text = texts();
    @if (order.hasValue()) {
      @let current = order.value();
      <p class="text-sm font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400">
        {{ text.order(current.number) }}
      </p>

      <section
        aria-labelledby="status-heading"
        class="mt-1 max-w-2xl"
        aria-live="polite"
        [attr.aria-busy]="retrying()"
      >
        @switch (current.status) {
          @case ('paid') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.paid }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.paidNote }}
            </p>
          }
          @case ('payment_pending') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.pending }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.pendingNote }}
            </p>
            <button
              type="button"
              [class]="button"
              class="mt-4"
              [disabled]="retrying()"
              (click)="retry()"
            >
              {{ retrying() ? text.checking : text.checkAgain }}
            </button>
          }
          @case ('awaiting_payment') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.awaiting }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.awaitingNote }}
            </p>
            <button
              type="button"
              [class]="button"
              class="mt-4"
              [disabled]="retrying()"
              (click)="retry()"
            >
              {{ retrying() ? text.paying : text.payAgain }}
            </button>
          }
          @case ('payment_failed') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.failed }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ failureReason() }} {{ text.nothingCharged }}
            </p>
            <p class="mt-1 text-zinc-700 dark:text-zinc-300">{{ text.cartStill }}</p>
            <div class="mt-4 flex flex-wrap items-center gap-4">
              <a routerLink="/checkout" [state]="{ order: current }" [class]="button">{{
                text.anotherCard
              }}</a>
              <a routerLink="/cart" [class]="secondary">{{ text.backToCart }}</a>
            </div>
          }
          @case ('shipped') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.shipped }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.shippedNote }}
            </p>
          }
          @case ('cancelled') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.cancelled }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">{{ text.cancelledNote }}</p>
          }
          @case ('partially_refunded') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.partlyRefunded }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.wentBack(current.refunded | money) }}
            </p>
          }
          @case ('refunded') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              {{ text.refunded }}
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ text.wentBack(current.refunded | money) }}
            </p>
          }
        }
        @if (following()) {
          <p class="mt-3 text-sm text-zinc-600 dark:text-zinc-400">
            {{ text.following }}
          </p>
        }
        @if (retryFailed()) {
          <p role="alert" class="mt-3 text-sm font-medium text-red-700 dark:text-red-400">
            {{ text.unreachable }}
          </p>
        }
      </section>

      <div class="mt-10 grid gap-8 lg:grid-cols-[1fr_20rem]">
        <section aria-labelledby="products-heading">
          <h2 id="products-heading" class="text-lg font-semibold">{{ text.products }}</h2>
          <ul
            class="mt-3 divide-y divide-zinc-200 rounded-lg border border-zinc-200 bg-white dark:divide-zinc-800 dark:border-zinc-800 dark:bg-zinc-900"
          >
            @for (line of current.lines; track line.slug) {
              <li class="flex flex-wrap items-baseline justify-between gap-4 p-4">
                <div>
                  <p
                    class="text-xs font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400"
                  >
                    {{ line.brand }}
                  </p>
                  <a
                    [routerLink]="['/products', line.slug]"
                    class="font-semibold hover:underline"
                    >{{ line.name }}</a
                  >
                  <p class="text-sm text-zinc-600 dark:text-zinc-400">
                    {{ line.quantity }} × {{ line.unitPrice | money }}
                  </p>
                </div>
                <p class="font-semibold">{{ line.total | money }}</p>
              </li>
            }
          </ul>
          <p class="mt-4 flex items-baseline justify-between px-4">
            <span>{{ text.total }}</span>
            <span class="text-2xl font-bold" data-testid="order-total">{{
              current.total | money
            }}</span>
          </p>
        </section>

        <aside
          class="h-fit space-y-6 rounded-lg border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-900"
        >
          <div>
            <h2 class="font-semibold">{{ text.shippingTo }}</h2>
            <address class="mt-2 text-sm text-zinc-700 not-italic dark:text-zinc-300">
              {{ current.customer.name }}<br />
              {{ current.shippingAddress.line1 }}<br />
              @if (current.shippingAddress.line2) {
                {{ current.shippingAddress.line2 }}<br />
              }
              {{ current.shippingAddress.postalCode }} {{ current.shippingAddress.city }}<br />
              {{ current.shippingAddress.province }}
            </address>
          </div>
          <div>
            <h2 class="font-semibold">{{ text.contact }}</h2>
            <p class="mt-2 text-sm text-zinc-700 dark:text-zinc-300">
              {{ current.customer.email }}
            </p>
          </div>
          @if (current.testCard || current.mercadoPago) {
            <div>
              <h2 class="font-semibold">{{ text.testCard }}</h2>
              <p class="mt-2 text-sm text-zinc-700 dark:text-zinc-300">
                @if (current.mercadoPago; as card) {
                  Mercado Pago · <span class="capitalize">{{ card.brand }}</span>
                } @else {
                  {{ current.testCard?.label }}
                }
              </p>
            </div>
          }
        </aside>
      </div>
    } @else if (notFound()) {
      <section class="max-w-xl">
        <h1 class="text-3xl font-bold tracking-tight">{{ text.notFound }}</h1>
        <p class="mt-4 text-zinc-600 dark:text-zinc-400">
          {{ text.notFoundWhy }}
        </p>
        <a routerLink="/" [class]="button" class="mt-6">{{ text.backToCatalog }}</a>
      </section>
    } @else if (order.error()) {
      <div
        role="alert"
        class="rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        <p>{{ text.loadFailed }}</p>
        <button type="button" class="mt-2 font-medium underline" (click)="order.reload()">
          {{ text.tryAgain }}
        </button>
      </div>
    } @else {
      <div [attr.aria-label]="text.loading" class="space-y-4">
        <div class="h-8 w-2/3 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
      </div>
    }
  `,
})
export class OrderPage {
  /** The order's id, from the address (/orders/:id): only the browser that placed it knows it (D-019). */
  readonly id = input.required<string>();

  private readonly http = inject(HttpClient);
  private readonly title = inject(Title);
  private readonly document = inject(DOCUMENT);
  private readonly refresh = inject(ORDER_REFRESH);
  private readonly language = inject(Language);

  protected readonly texts = injectTexts(ORDER_TEXTS);

  protected readonly button = button;
  protected readonly secondary = secondary;

  private readonly url = computed(() => `${ORDERS_URL}/${encodeURIComponent(this.id())}`);

  /** The name of its test card comes in the store's language, in every request below. */
  protected readonly order = httpResource<Order>(() => ({
    url: this.url(),
    headers: this.language.headers(),
  }));

  /** An id that is not a UUID is 400: no such order either. */
  protected readonly notFound = computed(() => {
    const status = (this.order.error() as { status?: number } | undefined)?.status;
    return status === 404 || status === 400;
  });

  protected readonly retrying = signal(false);
  protected readonly retryFailed = signal(false);

  /** How many times the page has checked the order by itself since it last changed hands. */
  private readonly checks = signal(0);
  /** Bumped by a retry, so an older check that answers after it is dropped. */
  private generation = 0;

  /** Whether the page is following the order by itself: it waits for its payment, and the page has not given up. */
  protected readonly following = computed(
    () =>
      this.order.hasValue() &&
      WAITING.has(this.order.value().status) &&
      this.checks() < this.refresh.tries,
  );

  protected readonly failureReason = computed(() => {
    const payment = this.order.hasValue() ? this.order.value().payment : null;
    const text = this.texts().failures;
    if (payment?.status === 'declined') {
      switch (payment.reason) {
        case 'insufficient_funds':
          return text.insufficientFunds;
        case 'card_blocked':
          return text.cardBlocked;
        default:
          return text.declined;
      }
    }
    if (payment?.status === 'failed') {
      return text.noProcessor;
    }
    return text.other;
  });

  constructor() {
    // One check at a time: the next is scheduled once the last one answered.
    effect((onCleanup) => {
      this.checks();
      if (!this.following() || this.retrying()) {
        return;
      }
      const timer = setTimeout(() => this.check(), this.refresh.everyMs);
      onCleanup(() => clearTimeout(timer));
    });
    effect(() => {
      const text = this.texts();
      if (this.order.hasValue()) {
        this.title.setTitle(pageTitle(text.order(this.order.value().number)));
      } else {
        this.title.setTitle(pageTitle(this.notFound() ? text.notFound : text.yourOrder));
      }
    });
  }

  /** Reads the order again; a check that fails changes nothing on the page, and the next one tries again. */
  private check(): void {
    const counted = () => this.checks.update((count) => count + 1);
    if (this.document.visibilityState === 'hidden') {
      counted(); // Nobody is looking: no request, but the time still counts.
      return;
    }
    const generation = this.generation;
    this.http.get<Order>(this.url(), { headers: this.language.headers() }).subscribe({
      next: (order) => {
        if (generation === this.generation) {
          this.order.set(order);
        }
        counted();
      },
      error: counted,
    });
  }

  /**
   * The store asks the orchestrator again, with the order's card and key: that completes a payment that was not
   * answered, or finds out how an unknown one ended, and never charges twice.
   */
  protected retry(): void {
    if (this.retrying()) {
      return;
    }
    this.generation++;
    this.retrying.set(true);
    this.retryFailed.set(false);
    this.checks.set(0);
    const headers = this.language.headers();
    this.http.post<Order>(`${this.url()}/payment`, null, { headers }).subscribe({
      next: (order) => {
        this.order.set(order);
        this.retrying.set(false);
      },
      error: () => {
        this.retrying.set(false);
        this.retryFailed.set(true);
      },
    });
  }
}
