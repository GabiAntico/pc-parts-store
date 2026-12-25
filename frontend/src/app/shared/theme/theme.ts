import { computed, DOCUMENT, effect, inject, Injectable, signal } from '@angular/core';

export type ThemeChoice = 'system' | 'light' | 'dark';

const STORAGE_KEY = 'theme';
const CHOICES: readonly ThemeChoice[] = ['system', 'light', 'dark'];

/**
 * The visitor's theme. "system" follows the operating system through CSS alone; "light" and "dark" put
 * their class on <html>, which overrides it (D-015). The choice is kept in localStorage.
 */
@Injectable({ providedIn: 'root' })
export class Theme {
  private readonly document = inject(DOCUMENT);
  private readonly storage = this.document.defaultView?.localStorage;

  readonly choice = signal<ThemeChoice>(this.stored());

  private readonly system = this.document.defaultView?.matchMedia?.('(prefers-color-scheme: dark)');
  private readonly systemDark = signal(this.system?.matches ?? false);

  /** Whether the page is dark now, for what CSS cannot reach, such as the fields in another site's frame. */
  readonly dark = computed(() =>
    this.choice() === 'system' ? this.systemDark() : this.choice() === 'dark',
  );

  constructor() {
    this.system?.addEventListener('change', ({ matches }) => this.systemDark.set(matches));
    effect(() => {
      const choice = this.choice();
      const classes = this.document.documentElement.classList;
      classes.toggle('light', choice === 'light');
      classes.toggle('dark', choice === 'dark');
      try {
        if (choice === 'system') {
          this.storage?.removeItem(STORAGE_KEY);
        } else {
          this.storage?.setItem(STORAGE_KEY, choice);
        }
      } catch {
        // Storage can be unavailable (private mode, blocked cookies): the choice then lasts the visit.
      }
    });
  }

  /** system → light → dark → system. */
  next(): void {
    const index = CHOICES.indexOf(this.choice());
    this.choice.set(CHOICES[(index + 1) % CHOICES.length]);
  }

  private stored(): ThemeChoice {
    try {
      const value = this.storage?.getItem(STORAGE_KEY);
      return CHOICES.find((choice) => choice === value) ?? 'system';
    } catch {
      return 'system';
    }
  }
}
