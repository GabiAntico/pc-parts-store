import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import {
  afterNextRender,
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  DOCUMENT,
  ElementRef,
  inject,
  Injector,
  linkedSignal,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { from } from 'rxjs';
import { injectTexts, Language } from '../../shared/language/language';
import { MoneyPipe } from '../../shared/money';
import { Cart } from '../cart/cart';
import { CartQuote, QUOTE_URL, QuoteRequest } from '../cart/cart-api';
import { FIELD, notBlank } from './checkout-field';
import { CHECKOUT_TEXTS } from './checkout-texts';
import { MercadoPagoForm } from './mercado-pago-form';
import {
  CART_NOT_READY,
  ChosenCard,
  Order,
  ORDER_EXISTS,
  ORDERS_URL,
  PAYMENT_OPTIONS_URL,
  PaymentOptions,
  PAYMENTS_UNAVAILABLE,
  PlaceOrderRequest,
  POSTAL_CODE,
  PROVINCES,
  TEST_CARDS_URL,
  TestCard,
} from './order-api';

/** Why the order was not placed, as the page explains it. */
type Failure =
  'cart_changed' | 'already_placed' | 'payments_unavailable' | 'rejected' | 'unreachable';

/** The choice that is not one of the test cards. */
const MERCADO_PAGO = 'mercado-pago';

const option =
  'flex cursor-pointer gap-3 rounded-lg border border-zinc-200 bg-white p-3 has-checked:border-brand-600 has-checked:ring-1 has-checked:ring-brand-600 dark:border-zinc-800 dark:bg-zinc-900';

@Component({
  selector: 'app-checkout-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, MoneyPipe, MercadoPagoForm],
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
        <p>{{ text.pricesFailed }}</p>
        <button type="button" class="mt-2 font-medium underline" (click)="quote.reload()">
          {{ text.tryAgain }}
        </button>
      </div>
    } @else if (shown(); as current) {
      @if (!current.ready) {
        <section class="mt-6 max-w-xl" role="status">
          <p class="font-medium text-amber-700 dark:text-amber-400">
            {{ text.notReady }}
          </p>
          <a
            routerLink="/cart"
            class="mt-6 inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700"
            >{{ text.reviewCart }}</a
          >
        </section>
      } @else {
        <form
          class="mt-6 grid gap-8 lg:grid-cols-[1fr_20rem]"
          [formGroup]="form"
          (ngSubmit)="place()"
          novalidate
        >
          <div class="space-y-8">
            <fieldset class="space-y-4">
              <legend class="text-lg font-semibold">{{ text.contact }}</legend>
              <div>
                <label for="name" class="font-medium">{{ text.name }}</label>
                <input
                  id="name"
                  formControlName="name"
                  autocomplete="name"
                  [class]="field"
                  [attr.aria-invalid]="invalid('name')"
                  [attr.aria-describedby]="invalid('name') ? 'name-error' : null"
                />
                @if (invalid('name')) {
                  <p id="name-error" class="mt-1 text-sm text-red-700 dark:text-red-400">
                    {{ text.nameError }}
                  </p>
                }
              </div>
              <div>
                <label for="email" class="font-medium">{{ text.email }}</label>
                <input
                  id="email"
                  type="email"
                  formControlName="email"
                  autocomplete="email"
                  [class]="field"
                  [attr.aria-invalid]="invalid('email')"
                  [attr.aria-describedby]="invalid('email') ? 'email-error' : null"
                />
                @if (invalid('email')) {
                  <p id="email-error" class="mt-1 text-sm text-red-700 dark:text-red-400">
                    {{ text.emailError }}
                  </p>
                }
              </div>
            </fieldset>

            <fieldset class="space-y-4">
              <legend class="text-lg font-semibold">{{ text.address }}</legend>
              <div>
                <label for="line1" class="font-medium">{{ text.line1 }}</label>
                <input
                  id="line1"
                  formControlName="line1"
                  autocomplete="address-line1"
                  [class]="field"
                  [attr.aria-invalid]="invalid('line1')"
                  [attr.aria-describedby]="invalid('line1') ? 'line1-error' : null"
                />
                @if (invalid('line1')) {
                  <p id="line1-error" class="mt-1 text-sm text-red-700 dark:text-red-400">
                    {{ text.line1Error }}
                  </p>
                }
              </div>
              <div>
                <label for="line2" class="font-medium">
                  {{ text.line2 }}
                  <span class="font-normal text-zinc-600 dark:text-zinc-400">{{
                    text.optional
                  }}</span>
                </label>
                <input
                  id="line2"
                  formControlName="line2"
                  autocomplete="address-line2"
                  [class]="field"
                />
              </div>
              <div class="grid gap-4 sm:grid-cols-2">
                <div>
                  <label for="city" class="font-medium">{{ text.city }}</label>
                  <input
                    id="city"
                    formControlName="city"
                    autocomplete="address-level2"
                    [class]="field"
                    [attr.aria-invalid]="invalid('city')"
                    [attr.aria-describedby]="invalid('city') ? 'city-error' : null"
                  />
                  @if (invalid('city')) {
                    <p id="city-error" class="mt-1 text-sm text-red-700 dark:text-red-400">
                      {{ text.cityError }}
                    </p>
                  }
                </div>
                <div>
                  <label for="province" class="font-medium">{{ text.province }}</label>
                  <select
                    id="province"
                    formControlName="province"
                    autocomplete="address-level1"
                    [class]="field"
                    [attr.aria-invalid]="invalid('province')"
                    [attr.aria-describedby]="invalid('province') ? 'province-error' : null"
                  >
                    <option value="" disabled>{{ text.chooseOne }}</option>
                    @for (province of provinces; track province) {
                      <option [value]="province">{{ province }}</option>
                    }
                  </select>
                  @if (invalid('province')) {
                    <p id="province-error" class="mt-1 text-sm text-red-700 dark:text-red-400">
                      {{ text.provinceError }}
                    </p>
                  }
                </div>
              </div>
              <div class="sm:w-1/2">
                <label for="postalCode" class="font-medium">{{ text.postalCode }}</label>
                <input
                  id="postalCode"
                  formControlName="postalCode"
                  autocomplete="postal-code"
                  [class]="field"
                  [attr.aria-invalid]="invalid('postalCode')"
                  aria-describedby="postalCode-hint"
                />
                <p
                  id="postalCode-hint"
                  class="mt-1 text-sm"
                  [class]="
                    invalid('postalCode')
                      ? 'text-red-700 dark:text-red-400'
                      : 'text-zinc-600 dark:text-zinc-400'
                  "
                >
                  {{ text.postalCodeHint }}
                </p>
              </div>
            </fieldset>

            <fieldset>
              <legend class="text-lg font-semibold">{{ text.testCard }}</legend>
              <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                {{ text.testCardNote }}
              </p>
              @if (cards.hasValue()) {
                <div class="mt-4 space-y-2">
                  @for (card of cards.value(); track card.id) {
                    <label [class]="option">
                      <input
                        type="radio"
                        formControlName="card"
                        [value]="card.id"
                        [attr.value]="card.id"
                        class="mt-1 accent-brand-600"
                      />
                      <span>
                        <span class="block font-medium">{{ card.label }}</span>
                        <span class="block text-sm text-zinc-600 dark:text-zinc-400">{{
                          card.description
                        }}</span>
                      </span>
                    </label>
                  }
                </div>
              } @else if (cards.error()) {
                <div role="alert" class="mt-4 text-red-800 dark:text-red-200">
                  <p>{{ text.cardsFailed }}</p>
                  <button type="button" class="mt-2 font-medium underline" (click)="cards.reload()">
                    {{ text.tryAgain }}
                  </button>
                </div>
              } @else {
                <div
                  [attr.aria-label]="text.loadingCards"
                  class="mt-4 h-40 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"
                ></div>
              }
              <!-- Outside the list, which goes away while it loads in another language: its form must not. -->
              @if (mercadoPagoKey(); as publicKey) {
                <label [class]="option" class="mt-2">
                  <input
                    type="radio"
                    formControlName="card"
                    [value]="mercadoPago"
                    [attr.value]="mercadoPago"
                    class="mt-1 accent-brand-600"
                  />
                  <span>
                    <span class="block font-medium">{{ text.mercadoPago }}</span>
                    <span class="block text-sm text-zinc-600 dark:text-zinc-400">{{
                      text.mercadoPagoNote
                    }}</span>
                  </span>
                </label>
                @if (mercadoPagoOpened()) {
                  <app-mercado-pago-form
                    [hidden]="chosen() !== mercadoPago"
                    class="mt-2 block rounded-lg border border-zinc-200 p-4 dark:border-zinc-800"
                    [publicKey]="publicKey"
                  />
                }
              }
            </fieldset>
          </div>

          <aside
            aria-labelledby="summary-heading"
            class="h-fit rounded-lg border border-zinc-200 bg-white p-6 lg:sticky lg:top-22 dark:border-zinc-800 dark:bg-zinc-900"
          >
            <div class="flex items-baseline justify-between gap-4">
              <h2 id="summary-heading" class="text-lg font-semibold">{{ text.yourOrder }}</h2>
              <a
                routerLink="/cart"
                class="text-sm font-medium text-brand-700 hover:underline dark:text-brand-400"
                >{{ text.editCart }}</a
              >
            </div>
            <ul class="mt-4 space-y-2 text-sm" [class.opacity-60]="quote.isLoading()">
              @for (line of current.lines; track line.slug) {
                <li class="flex justify-between gap-4">
                  <span>{{ line.quantity }} × {{ line.product?.name }}</span>
                  @if (line.total; as total) {
                    <span class="shrink-0">{{ total | money }}</span>
                  }
                </li>
              }
            </ul>
            <p
              class="mt-4 flex items-baseline justify-between border-t border-zinc-200 pt-4 dark:border-zinc-800"
            >
              <span>{{ text.total }}</span>
              <span class="text-2xl font-bold" data-testid="checkout-total">{{
                current.total | money
              }}</span>
            </p>
            <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
              {{ text.priceNote }}
            </p>

            <div #failureMessage tabindex="-1" class="outline-none">
              @if (failure(); as reason) {
                <div
                  role="alert"
                  class="mt-4 rounded-md bg-red-50 p-3 text-sm text-red-800 dark:bg-red-950 dark:text-red-200"
                >
                  @switch (reason) {
                    @case ('cart_changed') {
                      <p>{{ text.cartChanged }}</p>
                      <a routerLink="/cart" class="mt-1 inline-block font-medium underline">{{
                        text.reviewCart
                      }}</a>
                    }
                    @case ('already_placed') {
                      <p>{{ text.alreadyPlaced }}</p>
                      <a
                        [routerLink]="['/orders', orderId]"
                        class="mt-1 inline-block font-medium underline"
                        >{{ text.seeOrder }}</a
                      >
                    }
                    @case ('payments_unavailable') {
                      <p>{{ text.paymentsUnavailable }}</p>
                    }
                    @case ('rejected') {
                      <p>{{ text.rejected }}</p>
                    }
                    @case ('unreachable') {
                      <p>{{ text.unreachable }}</p>
                    }
                  }
                </div>
              }
            </div>

            <button
              type="submit"
              class="mt-6 w-full rounded-md bg-brand-600 px-4 py-2.5 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60"
              [disabled]="placing() || (chosen() !== mercadoPago && !cards.hasValue())"
            >
              {{ placing() ? text.placing : text.place }}
            </button>
          </aside>
        </form>
      }
    } @else {
      <div [attr.aria-label]="text.loadingCart" class="mt-6 space-y-4">
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
        <div class="h-24 animate-pulse rounded bg-zinc-200 dark:bg-zinc-800"></div>
      </div>
    }
  `,
})
export class CheckoutPage {
  protected readonly cart = inject(Cart);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);
  private readonly injector = inject(Injector);
  private readonly language = inject(Language);

  protected readonly texts = injectTexts(CHECKOUT_TEXTS);

  /**
   * Chosen when the page opens, never by the backend: sending the order again (a retry, a double click) is the
   * same order, and is never charged twice. It is random, so only this browser knows it (D-019).
   */
  protected readonly orderId = crypto.randomUUID();

  protected readonly field = FIELD;
  protected readonly option = option;
  protected readonly mercadoPago = MERCADO_PAGO;
  protected readonly provinces = PROVINCES;

  /** Priced by the backend, as on the cart page: the browser never decides a price (D-018). */
  protected readonly quote = httpResource<CartQuote>(() => {
    const lines = this.cart.lines();
    if (lines.length === 0) {
      return undefined;
    }
    const body: QuoteRequest = { lines };
    return { url: QUOTE_URL, method: 'POST', body };
  });

  protected readonly shown = linkedSignal<CartQuote | undefined, CartQuote | undefined>({
    source: () => (this.quote.hasValue() ? this.quote.value() : undefined),
    computation: (value, previous) => value ?? previous?.value,
  });

  protected readonly cards = httpResource<TestCard[]>(() =>
    this.cart.lines().length > 0
      ? { url: TEST_CARDS_URL, headers: this.language.headers() }
      : undefined,
  );

  private readonly options = httpResource<PaymentOptions>(() =>
    this.cart.lines().length > 0 ? PAYMENT_OPTIONS_URL : undefined,
  );

  /**
   * Undefined when the store does not take Mercado Pago's cards, or could not say so: the test cards are there. Once
   * known it stays: its form must not go away while someone fills it in, such as when the cart changes in another tab.
   */
  protected readonly mercadoPagoKey = linkedSignal<string | undefined, string | undefined>({
    source: () =>
      this.options.hasValue() ? this.options.value().mercadoPago?.publicKey : undefined,
    computation: (key, previous) => key ?? previous?.value,
  });

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100), notBlank],
    }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(254)],
    }),
    line1: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(200), notBlank],
    }),
    line2: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(200)] }),
    city: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100), notBlank],
    }),
    province: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    postalCode: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(POSTAL_CODE)],
    }),
    card: new FormControl('approved', { nonNullable: true, validators: [Validators.required] }),
  });

  protected readonly chosen = toSignal(this.form.controls.card.valueChanges, {
    initialValue: this.form.controls.card.value,
  });
  /** Its form stays once opened: going to a test card and back keeps the card entered, and its token (D-019). */
  protected readonly mercadoPagoOpened = linkedSignal<string, boolean>({
    source: this.chosen,
    computation: (card, previous) => previous?.value === true || card === MERCADO_PAGO,
  });
  private readonly mercadoPagoForm = viewChild(MercadoPagoForm);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly placing = signal(false);
  protected readonly failure = signal<Failure | undefined>(undefined);
  private readonly submitted = signal(false);
  private readonly failureMessage = viewChild<ElementRef<HTMLElement>>('failureMessage');

  constructor() {
    // "Try another card" on a failed order brings its details, so the customer does not type them again.
    const previous = this.router.currentNavigation()?.extras.state?.['order'] as Order | undefined;
    if (previous) {
      this.form.patchValue({
        ...previous.customer,
        ...previous.shippingAddress,
        line2: previous.shippingAddress.line2 ?? '',
      });
    }
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || this.submitted());
  }

  protected place(): void {
    this.submitted.set(true);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.mercadoPagoForm()?.showErrors();
      // The first field to fix, once the page shows what is wrong with it.
      afterNextRender(
        () => this.document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus(),
        { injector: this.injector },
      );
      return;
    }
    if (this.placing()) {
      return;
    }
    this.placing.set(true);
    this.failure.set(undefined);
    const { card } = this.form.getRawValue();
    if (card !== MERCADO_PAGO) {
      this.send({ testCard: card });
      return;
    }
    // Leaving the page while Mercado Pago answers places nothing.
    from(this.mercadoPagoForm()?.card() ?? Promise.resolve(undefined))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((mercadoPago) => {
        if (mercadoPago) {
          this.send({ mercadoPago });
        } else {
          this.placing.set(false); // Its form says what to fix.
        }
      });
  }

  private send(card: ChosenCard): void {
    const value = this.form.getRawValue();
    const body: PlaceOrderRequest = {
      customer: { name: value.name.trim(), email: value.email.trim() },
      shippingAddress: {
        line1: value.line1.trim(),
        line2: value.line2.trim() || null,
        city: value.city.trim(),
        province: value.province,
        postalCode: value.postalCode.trim(),
      },
      lines: this.cart.lines(),
      ...card,
    };
    this.http.put<Order>(`${ORDERS_URL}/${this.orderId}`, body).subscribe({
      next: (order) => {
        // The cart stays only when the payment failed, so the customer can try another card.
        if (order.status !== 'payment_failed') {
          this.cart.clear();
        }
        void this.router.navigate(['/orders', order.id]);
      },
      error: (error: HttpErrorResponse) => {
        this.placing.set(false);
        const reason = failureOf(error);
        this.failure.set(reason);
        if (reason === 'cart_changed') {
          this.quote.reload();
        }
        // Read out by screen readers, and in view on a phone, where the button sits below the form.
        afterNextRender(() => this.failureMessage()?.nativeElement.focus(), {
          injector: this.injector,
        });
      },
    });
  }
}

function failureOf(error: HttpErrorResponse): Failure {
  const code = (error.error as { code?: string } | null)?.code;
  if (code === CART_NOT_READY) {
    return 'cart_changed';
  }
  if (code === ORDER_EXISTS) {
    return 'already_placed';
  }
  if (code === PAYMENTS_UNAVAILABLE) {
    return 'payments_unavailable';
  }
  return error.status >= 400 && error.status < 500 ? 'rejected' : 'unreachable';
}
