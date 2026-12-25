import { computed, DOCUMENT, effect, inject, Injectable, signal, Signal } from '@angular/core';

/** The languages of the store (D-029), by their ISO 639-1 code. */
export type LanguageCode = 'en' | 'es';

/** The language the store is shown in: the pages' texts, and those the API answers with. */
@Injectable({ providedIn: 'root' })
export class Language {
  private readonly document = inject(DOCUMENT);

  readonly current = signal<LanguageCode>('en');

  /**
   * For the requests whose answer has texts, such as a product. Read in an `httpResource`, it asks again when the
   * language changes.
   */
  readonly headers = computed(() => ({ 'Accept-Language': this.current() }));

  constructor() {
    // For screen readers, and for a browser that offers to translate the page.
    effect(() => (this.document.documentElement.lang = this.current()));
  }
}

/** A page's texts in every language: the compiler refuses one that is missing in any of them. */
export type Texts<T> = Readonly<Record<LanguageCode, T>>;

/** The English texts say which ones there are; the Spanish ones must be the same. */
export function defineTexts<T>(texts: { readonly en: T; readonly es: NoInfer<T> }): Texts<T> {
  return texts;
}

/** The texts in the current language. Call it where `inject` can be called. */
export function injectTexts<T>(texts: Texts<T>): Signal<T> {
  const language = inject(Language);
  return computed(() => texts[language.current()]);
}

/** "1 item", "2 items": both languages have one form for one, and another for everything else. */
export function count(amount: number, one: string, other: string): string {
  return `${amount} ${amount === 1 ? one : other}`;
}
