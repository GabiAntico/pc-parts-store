import { DOCUMENT, inject, Injectable } from '@angular/core';
import { LanguageCode } from '../../shared/language/language';

/**
 * The parts of MercadoPago.js the checkout uses
 * (https://github.com/mercadopago/sdk-js/blob/main/docs/fields.md). Its "secure fields" are frames of Mercado Pago's:
 * what is typed in them never reaches the store's page (D-031).
 */

export type SecureFieldName = 'cardNumber' | 'expirationDate' | 'securityCode';

export interface SecureField {
  /** @param container the id of the element the frame is put in */
  mount(container: string): void;
  unmount(): void;
  focus(): void;
  update(changes: { readonly settings?: object; readonly invalid?: boolean }): void;
  on(event: 'ready' | 'change' | 'focus' | 'blur', callback: () => void): void;
  /** The number's first digits, once there are enough of them, or null. Only for the card's number. */
  on(event: 'binChange', callback: (change: { readonly bin: string | null }) => void): void;
}

export interface SecureFieldOptions {
  readonly placeholder: string;
  readonly srLabel: string;
  readonly ariaRequired: boolean;
  readonly style: Readonly<Record<string, string>>;
}

export interface CardPaymentMethod {
  /** The card's brand, such as visa or master. */
  readonly id: string;
  readonly payment_type_id: string;
  readonly settings?: readonly { readonly card_number?: object; readonly security_code?: object }[];
}

export interface MercadoPago {
  readonly fields: {
    create(name: SecureFieldName, options: SecureFieldOptions): SecureField;
    /**
     * Changes the card for a one-use token. It rejects with a list of what is wrong in the fields, or with something
     * else when Mercado Pago cannot be reached or refuses it.
     */
    createCardToken(holder: {
      readonly cardholderName: string;
      readonly identificationType: string;
      readonly identificationNumber: string;
    }): Promise<{ readonly id: string } | undefined>;
  };
  getPaymentMethods(search: {
    readonly bin: string;
  }): Promise<{ readonly results: readonly CardPaymentMethod[] }>;
}

type MercadoPagoConstructor = new (publicKey: string, options: object) => MercadoPago;

export const SDK_URL = 'https://sdk.mercadopago.com/js/v2';

const LOCALES: Readonly<Record<LanguageCode, string>> = { en: 'en-US', es: 'es-AR' };

/** Loads Mercado Pago's script the first time someone chooses to pay with it, and never for anyone else. */
@Injectable({ providedIn: 'root' })
export class MercadoPagoLoader {
  private readonly document = inject(DOCUMENT);
  private script: Promise<void> | undefined;

  /** @throws when the script cannot be loaded; asking again tries again */
  async create(publicKey: string, language: LanguageCode): Promise<MercadoPago> {
    await (this.script ??= this.load());
    const { MercadoPago } = this.document.defaultView as unknown as {
      MercadoPago: MercadoPagoConstructor;
    };
    // A store that takes test cards needs neither its fraud prevention, which profiles the browser, nor its metrics.
    return new MercadoPago(publicKey, {
      locale: LOCALES[language],
      advancedFraudPrevention: false,
      trackingDisabled: true,
    });
  }

  private load(): Promise<void> {
    return new Promise((resolve, reject) => {
      const script = this.document.createElement('script');
      script.src = SDK_URL;
      script.onload = () => resolve();
      script.onerror = () => {
        script.remove();
        this.script = undefined;
        reject(new Error('MercadoPago.js could not be loaded.'));
      };
      this.document.head.append(script);
    });
  }
}
