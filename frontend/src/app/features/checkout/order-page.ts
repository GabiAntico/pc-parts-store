import { HttpClient, httpResource } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { MoneyPipe } from '../../shared/money';
import { pageTitle } from '../../shared/store-title-strategy';
import { Order, ORDERS_URL, placeOrderRequest } from './order-api';

const button =
  'inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60';
const secondary = 'inline-block font-medium text-brand-700 underline dark:text-brand-400';

@Component({
  selector: 'app-order-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MoneyPipe],
  template: `
    @if (order.hasValue()) {
      @let current = order.value();
      <p class="text-sm font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400">
        Order {{ current.number }}
      </p>

      <section
        aria-labelledby="status-heading"
        class="mt-1 max-w-2xl"
        [attr.aria-busy]="retrying()"
      >
        @switch (current.status) {
          @case ('paid') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              Thank you: your order is paid
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              The money is held on your card, and taken when the order ships.
            </p>
          }
          @case ('payment_pending') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              Your payment is being confirmed
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              The card's processor did not answer in time. Your products are reserved, and you will
              never be charged twice; this usually takes a minute or two.
            </p>
            <button
              type="button"
              [class]="button"
              class="mt-4"
              [disabled]="retrying()"
              (click)="retry()"
            >
              {{ retrying() ? 'Checking…' : 'Check again' }}
            </button>
          }
          @case ('awaiting_payment') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              Your order is placed, but not paid yet
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              The payment service did not answer. Your products are reserved; trying again will
              never charge you twice.
            </p>
            <button
              type="button"
              [class]="button"
              class="mt-4"
              [disabled]="retrying()"
              (click)="retry()"
            >
              {{ retrying() ? 'Trying…' : 'Try the payment again' }}
            </button>
          }
          @case ('payment_failed') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              The payment did not go through
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">
              {{ failureReason() }} Nothing was charged.
            </p>
            <p class="mt-1 text-zinc-700 dark:text-zinc-300">Your cart still has these products.</p>
            <div class="mt-4 flex flex-wrap items-center gap-4">
              <a routerLink="/checkout" [state]="{ order: current }" [class]="button"
                >Try another card</a
              >
              <a routerLink="/cart" [class]="secondary">Back to your cart</a>
            </div>
          }
          @case ('shipped') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              Your order shipped
            </h1>
          }
          @case ('cancelled') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              This order was cancelled
            </h1>
            <p class="mt-3 text-zinc-700 dark:text-zinc-300">The hold on your card was released.</p>
          }
          @case ('partially_refunded') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              Part of this order was refunded
            </h1>
          }
          @case ('refunded') {
            <h1 id="status-heading" class="text-3xl font-bold tracking-tight">
              This order was refunded
            </h1>
          }
        }
        @if (retryFailed()) {
          <p role="alert" class="mt-3 text-sm font-medium text-red-700 dark:text-red-400">
            The store could not be reached. Try again in a moment.
          </p>
        }
      </section>

      <div class="mt-10 grid gap-8 lg:grid-cols-[1fr_20rem]">
        <section aria-labelledby="products-heading">
          <h2 id="products-heading" class="text-lg font-semibold">Products</h2>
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
            <span>Total</span>
            <span class="text-2xl font-bold" data-testid="order-total">{{
              current.total | money
            }}</span>
          </p>
        </section>

        <aside
          class="h-fit space-y-6 rounded-lg border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-900"
        >
          <div>
            <h2 class="font-semibold">Shipping to</h2>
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
            <h2 class="font-semibold">Contact</h2>
            <p class="mt-2 text-sm text-zinc-700 dark:text-zinc-300">
              {{ current.customer.email }}
            </p>
          </div>
          @if (current.testCard; as card) {
            <div>
              <h2 class="font-semibold">Test card</h2>
              <p class="mt-2 text-sm text-zinc-700 dark:text-zinc-300">
                {{ card.label }}
              </p>
            </div>
          }
        </aside>
      </div>
    } @else if (notFound()) {
      <section class="max-w-xl">
        <h1 class="text-3xl font-bold tracking-tight">Order not found</h1>
        <p class="mt-4 text-zinc-600 dark:text-zinc-400">
          Check the address: it is the one this browser opened when the order was placed.
        </p>
        <a routerLink="/" [class]="button" class="mt-6">Back to the catalog</a>
      </section>
    } @else if (order.error()) {
      <div
        role="alert"
        class="rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        <p>The order could not be loaded.</p>
        <button type="button" class="mt-2 font-medium underline" (click)="order.reload()">
          Try again
        </button>
      </div>
    } @else {
      <div aria-label="Loading your order" class="space-y-4">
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

  protected readonly button = button;
  protected readonly secondary = secondary;

  protected readonly order = httpResource<Order>(
    () => `${ORDERS_URL}/${encodeURIComponent(this.id())}`,
  );

  /** An id that is not a UUID is 400: no such order either. */
  protected readonly notFound = computed(() => {
    const status = (this.order.error() as { status?: number } | undefined)?.status;
    return status === 404 || status === 400;
  });

  protected readonly retrying = signal(false);
  protected readonly retryFailed = signal(false);

  protected readonly failureReason = computed(() => {
    const payment = this.order.hasValue() ? this.order.value().payment : null;
    if (payment?.status === 'declined') {
      switch (payment.reason) {
        case 'insufficient_funds':
          return 'The card was declined: not enough funds.';
        case 'card_blocked':
          return 'The card was declined: it is blocked.';
        default:
          return 'The card was declined.';
      }
    }
    if (payment?.status === 'failed') {
      return 'No payment processor was available to take it.';
    }
    return 'The payment service could not process it.';
  });

  constructor() {
    effect(() => {
      if (this.order.hasValue()) {
        this.title.setTitle(pageTitle(`Order ${this.order.value().number}`));
      } else if (this.notFound()) {
        this.title.setTitle(pageTitle('Order not found'));
      }
    });
  }

  /**
   * Sends the order again, as it was placed: the store asks the orchestrator again with the same key, which
   * completes a payment that was not answered, or finds out how an unknown one ended, and never charges twice.
   */
  protected retry(): void {
    const current = this.order.hasValue() ? this.order.value() : undefined;
    const request = current && placeOrderRequest(current);
    if (!current || !request || this.retrying()) {
      return;
    }
    this.retrying.set(true);
    this.retryFailed.set(false);
    this.http.put<Order>(`${ORDERS_URL}/${current.id}`, request).subscribe({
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
