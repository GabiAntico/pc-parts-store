import { computed, DOCUMENT, effect, inject, Injectable, signal, Signal } from '@angular/core';

/** The languages of the store (D-029), by their ISO 639-1 code. */
export const LANGUAGES = ['es', 'en'] as const;

export type LanguageCode = (typeof LANGUAGES)[number];

/**
 * How each language writes amounts and dates. The store sells in Argentina, and its Spanish is written as there; its
 * English writes "24 Dec 2026", which reads the same everywhere, unlike 12/24.
 */
const LOCALES: Readonly<Record<LanguageCode, string>> = { en: 'en-GB', es: 'es-AR' };

const STORAGE_KEY = 'language';

/**
 * The language the store is shown in: the pages' texts, and those the API answers with. It is the one the visitor
 * chose, kept in localStorage, or else the first of the browser's languages that the store speaks.
 */
@Injectable({ providedIn: 'root' })
export class Language {
  private readonly document = inject(DOCUMENT);

  private readonly window = this.document.defaultView;

  readonly current = signal<LanguageCode>(this.stored() ?? this.browsers() ?? 'en');

  /** For Intl: how the current language writes amounts and dates. */
  readonly locale = computed(() => LOCALES[this.current()]);

  /**
   * For the requests whose answer has texts, such as a product. Read in an `httpResource`, it asks again when the
   * language changes.
   */
  readonly headers = computed(() => ({ 'Accept-Language': this.current() }));

  constructor() {
    // For screen readers, and for a browser that offers to translate the page.
    effect(() => (this.document.documentElement.lang = this.current()));
  }

  /** Changes the language, and remembers it: only what someone chose is kept, never a guess. */
  choose(language: LanguageCode): void {
    this.current.set(language);
    try {
      this.window?.localStorage.setItem(STORAGE_KEY, language);
    } catch {
      // Storage can be unavailable (private mode, blocked cookies): the choice then lasts the visit.
    }
  }

  private stored(): LanguageCode | undefined {
    try {
      return spoken(this.window?.localStorage.getItem(STORAGE_KEY));
    } catch {
      return undefined;
    }
  }

  private browsers(): LanguageCode | undefined {
    return this.window?.navigator.languages.map(spoken).find((language) => !!language);
  }
}

/** The store's language for a tag such as "es-AR" or "en", if it has it. */
function spoken(tag: string | null | undefined): LanguageCode | undefined {
  const code = tag?.split('-')[0].toLowerCase();
  return LANGUAGES.find((language) => language === code);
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
