import {
  afterNextRender,
  afterRenderEffect,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  inject,
  Injector,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { injectTexts, Language, LanguageCode } from '../../shared/language/language';
import { Theme } from '../../shared/theme/theme';
import { FIELD, FIELD_ERROR, FRAME, notBlank } from './checkout-field';
import { MercadoPago, MercadoPagoLoader, SecureField, SecureFieldName } from './mercado-pago';
import { MERCADO_PAGO_TEXTS } from './mercado-pago-texts';
import { MercadoPagoCard } from './order-api';

const SECURE_FIELDS: readonly SecureFieldName[] = ['cardNumber', 'expirationDate', 'securityCode'];

const TEST_CARDS_PAGE =
  'https://www.mercadopago.com.ar/developers/es/docs/checkout-api-orders/resources/test-cards';

/**
 * Mercado Pago's card form (D-031): the number, the date and the code are frames of Mercado Pago's, which change them
 * for a one-use token. The store's page never sees them, and nothing here is kept once the page closes.
 */
@Component({
  selector: 'app-mercado-pago-form',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule],
  template: `
    @let text = texts();
    <p class="text-sm font-medium">
      {{ text.warning }}
      <a [href]="testCardsPage" target="_blank" rel="noopener" class="underline">{{
        text.testCards
      }}</a>
    </p>
    @if (state() === 'loading') {
      <p role="status" class="mt-3 text-sm text-zinc-600 dark:text-zinc-400">{{ text.loading }}</p>
    } @else if (state() === 'failed') {
      <div role="alert" class="mt-3 text-red-800 dark:text-red-200">
        <p>{{ text.loadFailed }}</p>
        <button type="button" class="mt-1 font-medium underline" (click)="reload()">
          {{ text.tryAgain }}
        </button>
      </div>
    }

    <div class="mt-4 grid gap-4 sm:grid-cols-2" [formGroup]="holder" [hidden]="state() !== 'ready'">
      @for (name of secureFields; track name) {
        <div [class.sm:col-span-2]="name === 'cardNumber'">
          <!-- Its frame carries the same text as its own label, for screen readers. -->
          <span class="font-medium" aria-hidden="true">{{ text[name] }}</span>
          <div
            [id]="'mercado-pago-' + name"
            [class]="frame"
            [attr.data-focused]="focused() === name ? '' : null"
            [attr.data-invalid]="wrong().has(name) ? '' : null"
          ></div>
          @if (wrong().has(name)) {
            <p [class]="fieldError">{{ text[errors[name]] }}</p>
          }
        </div>
      }
      <div>
        <label for="card-holder" class="font-medium">{{ text.holder }}</label>
        <input
          id="card-holder"
          formControlName="name"
          autocomplete="cc-name"
          [class]="field"
          [attr.aria-invalid]="invalid('name')"
          [attr.aria-describedby]="invalid('name') ? 'card-holder-error' : null"
        />
        @if (invalid('name')) {
          <p id="card-holder-error" [class]="fieldError">{{ text.holderError }}</p>
        }
      </div>
      <div>
        <label for="card-dni" class="font-medium">{{ text.dni }}</label>
        <input
          id="card-dni"
          formControlName="dni"
          inputmode="numeric"
          autocomplete="off"
          [class]="field"
          [attr.aria-invalid]="invalid('dni')"
          [attr.aria-describedby]="invalid('dni') ? 'card-dni-error' : null"
        />
        @if (invalid('dni')) {
          <p id="card-dni-error" [class]="fieldError">{{ text.dniError }}</p>
        }
      </div>
    </div>
    @if (kept()) {
      <p role="status" class="mt-3 text-sm text-zinc-700 dark:text-zinc-300">{{ text.kept }}</p>
    }
    @if (problem(); as reason) {
      <p role="alert" class="mt-3 text-sm font-medium text-red-700 dark:text-red-400">
        {{ text[reason] }}
      </p>
    }
  `,
})
export class MercadoPagoForm {
  readonly publicKey = input.required<string>();

  private readonly loader = inject(MercadoPagoLoader);
  private readonly language = inject(Language);
  private readonly theme = inject(Theme);
  private readonly injector = inject(Injector);
  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly texts = injectTexts(MERCADO_PAGO_TEXTS);

  protected readonly field = FIELD;
  protected readonly frame = FRAME;
  protected readonly fieldError = FIELD_ERROR;
  protected readonly secureFields = SECURE_FIELDS;
  protected readonly testCardsPage = TEST_CARDS_PAGE;
  protected readonly errors = {
    cardNumber: 'cardNumberError',
    expirationDate: 'expirationDateError',
    securityCode: 'securityCodeError',
  } as const;

  protected readonly holder = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100), notBlank],
    }),
    dni: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\s*\d{7,8}\s*$/)],
    }),
  });

  protected readonly state = signal<'loading' | 'ready' | 'failed'>('loading');
  protected readonly focused = signal<SecureFieldName | undefined>(undefined);
  /** The frames to fix, as Mercado Pago says when it is asked for the token. */
  protected readonly wrong = signal<ReadonlySet<SecureFieldName>>(new Set());
  protected readonly problem = signal<'notCredit' | 'unreachable' | undefined>(undefined);
  /** The frames are empty again, but the card entered in them before is still the one to pay with. */
  protected readonly kept = signal(false);
  private readonly submitted = signal(false);
  private readonly loads = signal(0);

  private mercadoPago: MercadoPago | undefined;
  private fields = new Map<SecureFieldName, SecureField>();
  private bin: string | null = null;
  /** The brand of the number's first digits, being asked for or known. */
  private brand: Promise<string | undefined> | undefined;
  /**
   * The card already changed for its token, until someone changes it: sending the order again must send the same one
   * (D-019), even if the frames were made again in between.
   */
  private entered: MercadoPagoCard | undefined;
  /** Counts the changes, so a token that comes after one is not kept for what the form shows now. */
  private version = 0;

  constructor() {
    // The frames' texts and colors are fixed when they are made, so another language or theme makes them again.
    afterRenderEffect({
      write: (onCleanup) => {
        this.loads();
        const publicKey = this.publicKey();
        const language = this.language.current();
        const dark = this.theme.dark();
        const mounting = { current: true };
        onCleanup(() => {
          mounting.current = false;
          this.unmount();
        });
        untracked(() => void this.mount(publicKey, language, dark, mounting));
      },
    });
    this.holder.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.changed());
  }

  /** Shows what is missing in the store's own fields, when the checkout cannot be sent for another reason. */
  showErrors(): void {
    this.submitted.set(true);
  }

  /**
   * The card, changed for a one-use token by Mercado Pago; or undefined when something must be fixed first, which the
   * form then says. Asking again without changing anything gives the same card.
   */
  async card(): Promise<MercadoPagoCard | undefined> {
    this.submitted.set(true);
    this.problem.set(undefined);
    if (this.holder.invalid) {
      afterNextRender(
        () =>
          this.element.nativeElement.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus(),
        { injector: this.injector },
      );
      return undefined;
    }
    if (this.entered) {
      return this.entered;
    }
    if (!this.mercadoPago || this.state() !== 'ready') {
      this.problem.set('unreachable');
      return undefined;
    }
    const version = this.version;
    try {
      // Without a number there is no brand, and Mercado Pago says below what is missing.
      const { bin, mercadoPago } = this;
      const brand = bin ? await (this.brand ?? this.lookUp(bin)) : undefined;
      if (bin && !brand) {
        this.problem.set('notCredit');
        return undefined;
      }
      const { name, dni } = this.holder.getRawValue();
      const token = await mercadoPago.fields.createCardToken({
        cardholderName: name.trim(),
        identificationType: 'DNI',
        identificationNumber: dni.trim(),
      });
      if (!token || !brand) {
        this.problem.set('unreachable');
        return undefined;
      }
      const card = { brand, token: token.id };
      if (version === this.version) {
        this.entered = card;
        this.kept.set(mercadoPago !== this.mercadoPago);
      }
      return card;
    } catch (error) {
      const wrong = wrongFields(error);
      if (wrong.size > 0) {
        this.mark(wrong);
        this.fields.get(SECURE_FIELDS.find((name) => wrong.has(name))!)?.focus();
      } else {
        this.problem.set('unreachable');
      }
      return undefined;
    }
  }

  protected invalid(name: 'name' | 'dni'): boolean {
    const control = this.holder.controls[name];
    return control.invalid && (control.touched || this.submitted());
  }

  protected reload(): void {
    this.loads.update((count) => count + 1);
  }

  private async mount(
    publicKey: string,
    language: LanguageCode,
    dark: boolean,
    mounting: { readonly current: boolean },
  ): Promise<void> {
    this.state.set('loading');
    try {
      const mercadoPago = await this.loader.create(publicKey, language);
      if (!mounting.current) {
        return;
      }
      this.mercadoPago = mercadoPago;
      const text = this.texts();
      const ready = new Set<SecureFieldName>();
      for (const name of SECURE_FIELDS) {
        const field = mercadoPago.fields.create(name, {
          placeholder: name === 'expirationDate' ? text.expirationDatePlaceholder : '',
          srLabel: text[name],
          ariaRequired: true,
          style: {
            height: '100%',
            fontFamily: 'ui-sans-serif, system-ui, sans-serif',
            fontSize: '16px',
            color: dark ? '#f4f4f5' : '#18181b',
            placeholderColor: dark ? '#a1a1aa' : '#71717a',
          },
        });
        field.on('ready', () => {
          ready.add(name);
          if (mounting.current && ready.size === SECURE_FIELDS.length) {
            this.state.set('ready');
          }
        });
        field.on('change', () => this.changed(name));
        field.on('focus', () => this.focused.set(name));
        field.on('blur', () =>
          this.focused.update((other) => (other === name ? undefined : other)),
        );
        if (name === 'cardNumber') {
          field.on('binChange', ({ bin }) => this.numberStarts(bin));
        }
        field.mount(`mercado-pago-${name}`);
        this.fields.set(name, field);
      }
    } catch {
      if (mounting.current) {
        this.state.set('failed');
      }
    }
  }

  private unmount(): void {
    this.kept.set(this.entered !== undefined);
    for (const field of this.fields.values()) {
      field.unmount();
    }
    this.fields = new Map();
    this.mercadoPago = undefined;
    this.bin = null;
    this.brand = undefined;
    this.focused.set(undefined);
    this.wrong.set(new Set());
    this.problem.set(undefined);
  }

  /** Another card: the token is no longer the one of what the form shows. */
  private changed(name?: SecureFieldName): void {
    this.version++;
    this.entered = undefined;
    this.kept.set(false);
    this.problem.set(undefined);
    if (name && this.wrong().has(name)) {
      this.mark(new Set([...this.wrong()].filter((other) => other !== name)));
    }
  }

  private mark(wrong: ReadonlySet<SecureFieldName>): void {
    this.wrong.set(wrong);
    for (const [name, field] of this.fields) {
      field.update({ invalid: wrong.has(name) });
    }
  }

  private numberStarts(bin: string | null): void {
    this.bin = bin;
    this.brand = undefined;
    if (bin) {
      void this.lookUp(bin);
    }
  }

  /** Asks for the brand once per number; when that fails, it is asked for again when the order is placed. */
  private lookUp(bin: string): Promise<string | undefined> {
    const brand = this.recognize(bin);
    this.brand = brand;
    brand.catch(() => {
      if (this.brand === brand) {
        this.brand = undefined;
      }
    });
    return brand;
  }

  /** The brand of a credit card by its first digits, and how long its number and code are; undefined for any other. */
  private async recognize(bin: string): Promise<string | undefined> {
    const { results } = await this.mercadoPago!.getPaymentMethods({ bin });
    const credit = results.find((method) => method.payment_type_id === 'credit_card');
    const settings = credit?.settings?.[0];
    if (settings && this.bin === bin) {
      this.fields.get('cardNumber')?.update({ settings: settings.card_number });
      this.fields.get('securityCode')?.update({ settings: settings.security_code });
    }
    return credit?.id;
  }
}

/** The fields Mercado Pago names in its list of what is wrong; none when it answered anything else. */
function wrongFields(error: unknown): ReadonlySet<SecureFieldName> {
  const named = Array.isArray(error)
    ? error.map((each: { field?: string } | null) =>
        // The date is one field here, but its month and its year are checked apart.
        each?.field?.startsWith('expiration') ? 'expirationDate' : each?.field,
      )
    : [];
  return new Set(SECURE_FIELDS.filter((name) => named.includes(name)));
}
