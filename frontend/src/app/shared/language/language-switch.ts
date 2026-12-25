import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { defineTexts, injectTexts, Language, LANGUAGES, LanguageCode } from './language';

const TEXTS = defineTexts({ en: { language: 'Language' }, es: { language: 'Idioma' } });

/** Each language by its own name, whatever the current one: that is the name its readers look for. */
const NAMES: Readonly<Record<LanguageCode, string>> = { en: 'English', es: 'Español' };

/** The languages of the store, side by side; the current one is pressed. */
@Component({
  selector: 'app-language-switch',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      role="group"
      [attr.aria-label]="texts().language"
      class="flex rounded-md border border-zinc-300 p-0.5 text-xs font-semibold dark:border-zinc-700"
    >
      @for (code of languages; track code) {
        <button
          type="button"
          class="rounded px-1.5 py-1 uppercase"
          [class]="
            language.current() === code
              ? 'bg-zinc-200 text-zinc-900 dark:bg-zinc-700 dark:text-white'
              : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-300 dark:hover:text-white'
          "
          [attr.lang]="code"
          [attr.aria-label]="names[code]"
          [attr.aria-pressed]="language.current() === code"
          [title]="names[code]"
          (click)="language.choose(code)"
        >
          {{ code }}
        </button>
      }
    </div>
  `,
})
export class LanguageSwitch {
  protected readonly language = inject(Language);
  protected readonly texts = injectTexts(TEXTS);
  protected readonly languages = LANGUAGES;
  protected readonly names = NAMES;
}
