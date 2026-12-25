import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { defineTexts, injectTexts } from '../language/language';
import { Theme, ThemeChoice } from './theme';

const TEXTS = defineTexts({
  en: {
    themes: {
      system: 'Theme: system',
      light: 'Theme: light',
      dark: 'Theme: dark',
    } as Readonly<Record<ThemeChoice, string>>,
    change: 'Change theme',
  },
  es: {
    themes: { system: 'Tema: el del sistema', light: 'Tema: claro', dark: 'Tema: oscuro' },
    change: 'Cambiar tema',
  },
});

/** One button that moves through the themes; its label says the current one. */
@Component({
  selector: 'app-theme-toggle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button
      type="button"
      class="inline-flex size-9 items-center justify-center rounded-md text-zinc-600 hover:bg-zinc-200 hover:text-zinc-900 dark:text-zinc-300 dark:hover:bg-zinc-800 dark:hover:text-white"
      [attr.aria-label]="label() + '. ' + texts().change"
      [title]="label()"
      (click)="theme.next()"
    >
      @switch (theme.choice()) {
        @case ('light') {
          <svg
            aria-hidden="true"
            viewBox="0 0 24 24"
            class="size-5"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linecap="round"
          >
            <circle cx="12" cy="12" r="4" />
            <path
              d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
            />
          </svg>
        }
        @case ('dark') {
          <svg
            aria-hidden="true"
            viewBox="0 0 24 24"
            class="size-5"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linejoin="round"
          >
            <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" />
          </svg>
        }
        @default {
          <svg
            aria-hidden="true"
            viewBox="0 0 24 24"
            class="size-5"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linejoin="round"
          >
            <rect x="3" y="4" width="18" height="12" rx="2" />
            <path d="M8 20h8M12 16v4" />
          </svg>
        }
      }
    </button>
  `,
})
export class ThemeToggle {
  protected readonly theme = inject(Theme);
  protected readonly texts = injectTexts(TEXTS);
  protected readonly label = computed(() => this.texts().themes[this.theme.choice()]);
}
