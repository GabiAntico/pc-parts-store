import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import {
  afterNextRender,
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  ElementRef,
  inject,
  Injector,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { DateTimePipe } from '../../shared/date-time';
import { injectTexts, Language } from '../../shared/language/language';
import { formatMoney, Money, MoneyPipe, toMajorUnits, toMinorUnits } from '../../shared/money';
import { pageTitle } from '../../shared/store-title-strategy';
import {
  ADMIN_ORDERS_URL,
  AdminOrder,
  OrderAction,
  OrderProblem,
  REFUND_EXISTS,
} from './admin-api';
import { ADMIN_TEXTS, Message } from './admin-texts';
import { StatusBadge } from './status-badge';

const primary =
  'rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60';
const plain =
  'rounded-md border border-zinc-300 px-4 py-2 font-medium hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-60 dark:border-zinc-700 dark:hover:bg-zinc-800';
const card = 'rounded-lg border border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-900';

@Component({
  selector: 'app-admin-order-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateTimePipe, MoneyPipe, ReactiveFormsModule, RouterLink, StatusBadge],
  template: `
    @let text = texts();
    <a
      routerLink="/admin/orders"
      class="text-sm font-medium text-brand-700 hover:underline dark:text-brand-300"
      >← {{ text.allOrders }}</a
    >

    @if (details.hasValue()) {
      @let current = details.value();
      @let order = current.order;
      <div class="mt-3 flex flex-wrap items-center gap-3">
        <h1 class="text-3xl font-bold tracking-tight">{{ order.number }}</h1>
        <app-status-badge [status]="order.status" />
      </div>
      <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
        {{ text.dates(order.createdAt | dateTime, current.updatedAt | dateTime) }}
      </p>

      @if (current.conflictPaymentId) {
        <div
          class="mt-6 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
        >
          <p class="font-semibold">{{ text.conflictTitle }}</p>
          <p class="mt-1 text-sm">
            {{ text.conflictNote }}
          </p>
        </div>
      }

      @if (current.actions.length > 0 || done() || failure()) {
        <section aria-labelledby="actions-heading" class="mt-6 p-6" [class]="card">
          <h2 #heading id="actions-heading" tabindex="-1" class="sr-only">
            {{ text.actionsHeading }}
          </h2>
          <p
            #doneMessage
            role="status"
            tabindex="-1"
            class="font-medium text-emerald-800 dark:text-emerald-300"
          >
            {{ done()?.(text) }}
          </p>
          @if (failure(); as message) {
            <p
              #failureMessage
              role="alert"
              tabindex="-1"
              class="mb-4 font-medium text-red-700 dark:text-red-400"
            >
              {{ message(text) }}
            </p>
          }
          @if (chosen(); as action) {
            <form (submit)="confirm(action, $event)" [attr.aria-busy]="sending()">
              <h3 #question tabindex="-1" class="text-lg font-semibold">
                {{ text.actions[action].question }}
              </h3>
              <p class="mt-1 text-zinc-700 dark:text-zinc-300">
                {{ text.actions[action].consequence }}
              </p>
              @if (action === 'refund') {
                <div class="mt-4">
                  <label for="amount" class="font-medium">{{
                    text.amount(current.refundable.currency)
                  }}</label>
                  <input
                    id="amount"
                    type="number"
                    inputmode="decimal"
                    step="any"
                    [formControl]="amount"
                    class="mt-1 block w-56 rounded-md border border-zinc-300 bg-white px-3 py-2 tabular-nums aria-invalid:border-red-600 dark:border-zinc-700 dark:bg-zinc-900 dark:aria-invalid:border-red-500"
                    [attr.aria-invalid]="!!amountError()"
                    aria-describedby="amount-help"
                  />
                  <p
                    id="amount-help"
                    class="mt-1 text-sm"
                    [class]="
                      amountError()
                        ? 'text-red-700 dark:text-red-400'
                        : 'text-zinc-600 dark:text-zinc-400'
                    "
                  >
                    {{ amountError()?.(text) ?? text.upTo(current.refundable | money) }}
                  </p>
                </div>
              }
              <div class="mt-4 flex flex-wrap gap-3">
                <button type="submit" [class]="primary" [disabled]="sending()">
                  {{ sending() ? text.working : text.actions[action].confirm }}
                </button>
                <button type="button" [class]="plain" [disabled]="sending()" (click)="close()">
                  {{ text.notNow }}
                </button>
              </div>
            </form>
          } @else {
            <div class="flex flex-wrap gap-3" [class.mt-4]="!!done() && current.actions.length > 0">
              @for (action of current.actions; track action; let first = $first) {
                <button type="button" [class]="first ? primary : plain" (click)="choose(action)">
                  {{ text.actions[action].offer }}
                </button>
              }
            </div>
          }
        </section>
      }

      <div class="mt-8 grid gap-8 lg:grid-cols-[1fr_20rem]">
        <section aria-labelledby="products-heading">
          <h2 id="products-heading" class="text-lg font-semibold">{{ text.products }}</h2>
          <ul class="mt-3 divide-y divide-zinc-200 dark:divide-zinc-800" [class]="card">
            @for (line of order.lines; track line.slug) {
              <li class="flex flex-wrap items-baseline justify-between gap-4 p-4">
                <div>
                  <p class="font-semibold">{{ line.brand }} {{ line.name }}</p>
                  <p class="text-sm text-zinc-600 dark:text-zinc-400">
                    {{ line.quantity }} × {{ line.unitPrice | money }}
                  </p>
                </div>
                <p class="font-semibold tabular-nums">{{ line.total | money }}</p>
              </li>
            }
          </ul>
          <dl class="mt-4 space-y-1 px-4 tabular-nums" data-testid="amounts">
            <div class="flex items-baseline justify-between">
              <dt>{{ text.total }}</dt>
              <dd class="text-2xl font-bold">{{ order.total | money }}</dd>
            </div>
            @if (order.refunded.amount > 0) {
              <div class="flex items-baseline justify-between">
                <dt>{{ text.refunded }}</dt>
                <dd>{{ order.refunded | money }}</dd>
              </div>
              <div class="flex items-baseline justify-between">
                <dt>{{ text.leftToRefund }}</dt>
                <dd>{{ current.refundable | money }}</dd>
              </div>
            }
          </dl>
        </section>

        <aside class="h-fit space-y-6 p-6 text-sm" [class]="card">
          <div>
            <h2 class="text-base font-semibold">{{ text.customer }}</h2>
            <p class="mt-2">{{ order.customer.name }}</p>
            <p class="break-words">{{ order.customer.email }}</p>
          </div>
          <div>
            <h2 class="text-base font-semibold">{{ text.shipsTo }}</h2>
            <address class="mt-2 not-italic">
              {{ order.shippingAddress.line1 }}<br />
              @if (order.shippingAddress.line2) {
                {{ order.shippingAddress.line2 }}<br />
              }
              {{ order.shippingAddress.postalCode }} {{ order.shippingAddress.city }}<br />
              {{ order.shippingAddress.province }}
            </address>
          </div>
          <div>
            <h2 class="text-base font-semibold">{{ text.payment }}</h2>
            @if (order.payment; as payment) {
              <p class="mt-2">{{ text.paymentCode(payment.status) }}</p>
              @if (payment.reason) {
                <p>{{ text.paymentCode(payment.reason) }}</p>
              }
            } @else {
              <p class="mt-2">{{ text.noAnswer }}</p>
            }
            @if (current.conflictPaymentId ?? current.paymentId; as paymentId) {
              <p class="mt-1 font-mono text-xs break-all text-zinc-600 dark:text-zinc-400">
                {{ paymentId }}
              </p>
            }
          </div>
        </aside>
      </div>
    } @else if (notFound()) {
      <h1 class="mt-3 text-3xl font-bold tracking-tight">{{ text.notFound }}</h1>
    } @else if (details.error()) {
      <div
        role="alert"
        class="mt-6 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        <p>{{ text.orderFailed }}</p>
        <button type="button" class="mt-2 font-medium underline" (click)="details.reload()">
          {{ text.tryAgain }}
        </button>
      </div>
    } @else {
      <div
        [attr.aria-label]="text.loadingOrder"
        class="mt-6 h-64 animate-pulse rounded-lg bg-zinc-200 dark:bg-zinc-800"
      ></div>
    }
  `,
})
export class OrderDetailPage {
  /** From the address (/admin/orders/:id). */
  readonly id = input.required<string>();

  private readonly http = inject(HttpClient);
  private readonly title = inject(Title);
  private readonly injector = inject(Injector);
  private readonly language = inject(Language);

  protected readonly texts = injectTexts(ADMIN_TEXTS);
  protected readonly primary = primary;
  protected readonly plain = plain;
  protected readonly card = card;

  private readonly url = computed(() => `${ADMIN_ORDERS_URL}/${encodeURIComponent(this.id())}`);
  /** Asked for in no language: this page shows none of its texts, and asking again would close an open form. */
  protected readonly details = httpResource<AdminOrder>(() => this.url());

  protected readonly notFound = computed(() => {
    const status = (this.details.error() as { status?: number } | undefined)?.status;
    return status === 404 || status === 400;
  });

  /** The action being confirmed. */
  protected readonly chosen = signal<OrderAction | undefined>(undefined);
  protected readonly sending = signal(false);
  protected readonly done = signal<Message | undefined>(undefined);
  protected readonly failure = signal<Message | undefined>(undefined);
  protected readonly amountError = signal<Message | undefined>(undefined);
  protected readonly amount = new FormControl<number | null>(null);

  /**
   * The next refund's id (D-023). It changes only once the refund is known to be done, so trying again after an
   * answer that got lost is the same refund, and never gives the money back twice.
   */
  private refundId = crypto.randomUUID();

  private readonly heading = viewChild<ElementRef<HTMLElement>>('heading');
  private readonly doneMessage = viewChild<ElementRef<HTMLElement>>('doneMessage');
  private readonly question = viewChild<ElementRef<HTMLElement>>('question');
  private readonly failureMessage = viewChild<ElementRef<HTMLElement>>('failureMessage');

  constructor() {
    effect(() => {
      const text = this.texts();
      const order = this.details.hasValue() ? this.details.value().order.number : text.order;
      this.title.setTitle(pageTitle(text.orderTitle(order)));
    });
  }

  protected choose(action: OrderAction): void {
    if (action === 'refund' && this.details.hasValue()) {
      this.amount.setValue(toMajorUnits(this.details.value().refundable));
    }
    this.chosen.set(action);
    this.done.set(undefined);
    this.failure.set(undefined);
    this.amountError.set(undefined);
    this.focus(this.question);
  }

  protected close(): void {
    this.chosen.set(undefined);
    this.failure.set(undefined);
    this.focus(this.heading);
  }

  protected confirm(action: OrderAction, event: Event): void {
    event.preventDefault();
    if (this.sending() || !this.details.hasValue()) {
      return;
    }
    const request = this.request(action, this.details.value());
    if (!request) {
      return;
    }
    this.sending.set(true);
    this.failure.set(undefined);
    request.subscribe({
      next: (after) => {
        if (action === 'refund') {
          this.refundId = crypto.randomUUID();
        }
        this.details.set(after);
        this.sending.set(false);
        this.chosen.set(undefined);
        this.done.set((text) => text.actions[action].done);
        this.focus(this.doneMessage);
      },
      error: (error: HttpErrorResponse) => {
        this.sending.set(false);
        this.refused(error);
      },
    });
  }

  private request(action: OrderAction, current: AdminOrder): Observable<AdminOrder> | undefined {
    if (action !== 'refund') {
      return this.http.post<AdminOrder>(`${this.url()}/${action}`, null);
    }
    const { refundable } = current;
    const amount = toMinorUnits(this.amount.value ?? 0, refundable.currency);
    if (amount === undefined || amount <= 0 || amount > refundable.amount) {
      const write = (money: Money) => formatMoney(money, this.language.locale());
      const least = { amount: 1, currency: refundable.currency };
      this.amountError.set((text) => text.amountError(write(least), write(refundable)));
      return undefined;
    }
    this.amountError.set(undefined);
    return this.http.put<AdminOrder>(`${this.url()}/refunds/${this.refundId}`, { amount });
  }

  private refused(error: HttpErrorResponse): void {
    const code = (error.error as { code?: string } | null)?.code;
    if (error.status === 409) {
      // The order is not as the page shows it: another tab, or its payment moved on.
      if (code === REFUND_EXISTS) {
        this.refundId = crypto.randomUUID();
      }
      this.chosen.set(undefined);
      this.details.reload();
    }
    this.failure.set(
      (text) =>
        text.problems[code as OrderProblem] ?? (code ? text.otherProblem : text.unreachable),
    );
    this.focus(this.failureMessage);
  }

  /** The button that was pressed is gone: the focus goes to what took its place, which screen readers read out. */
  private focus(element: () => ElementRef<HTMLElement> | undefined): void {
    afterNextRender(() => element()?.nativeElement.focus(), { injector: this.injector });
  }
}
