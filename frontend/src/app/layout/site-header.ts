import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ThemeToggle } from '../shared/theme/theme-toggle';
import { STORE_NAME } from '../shared/store-title-strategy';

@Component({
  selector: 'app-site-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, ThemeToggle],
  template: `
    <header
      class="border-b border-zinc-200 bg-white/80 backdrop-blur dark:border-zinc-800 dark:bg-zinc-900/80"
    >
      <div class="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4">
        <a routerLink="/" class="flex items-center gap-2 text-lg font-semibold tracking-tight">
          <svg
            aria-hidden="true"
            viewBox="0 0 24 24"
            class="size-7 text-brand-600 dark:text-brand-400"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <rect x="6" y="6" width="12" height="12" rx="1.5" />
            <rect x="9.5" y="9.5" width="5" height="5" rx="0.5" />
            <path
              d="M9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4"
              stroke-linecap="round"
            />
          </svg>
          {{ storeName }}
        </a>
        <app-theme-toggle />
      </div>
    </header>
  `,
})
export class SiteHeader {
  protected readonly storeName = STORE_NAME;
}
