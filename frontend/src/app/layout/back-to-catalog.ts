import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { injectTexts } from '../shared/language/language';
import { LAYOUT_TEXTS } from './layout-texts';

/**
 * The way back to the catalog, on top of every other page (D-028). It returns to the list as the customer left
 * it: its category, its order and its page, which live in the catalog's address.
 */
@Component({
  selector: 'app-back-to-catalog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    @if (away()) {
      <a
        [routerLink]="list()"
        class="mb-6 inline-flex items-center gap-2 rounded-md border border-zinc-300 bg-white px-3 py-1.5 text-sm font-medium hover:bg-zinc-100 dark:border-zinc-700 dark:bg-zinc-900 dark:hover:bg-zinc-800"
      >
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          class="size-4"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <path d="M19 12H5M11 6l-6 6 6 6" />
        </svg>
        {{ texts().backToCatalog }}
      </a>
    }
  `,
})
export class BackToCatalog {
  private readonly router = inject(Router);
  protected readonly texts = injectTexts(LAYOUT_TEXTS);

  /** The last list the customer saw; the whole catalog, for whoever arrived straight at another page. */
  private readonly lastList = signal('/');
  protected readonly list = computed(() => this.router.parseUrl(this.lastList()));

  /** Whether the page on screen is any other than the catalog. */
  protected readonly away = signal(false);

  constructor() {
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(({ urlAfterRedirects: url }) => {
        const away = this.router.parseUrl(url).root.hasChildren();
        this.away.set(away);
        if (!away) {
          this.lastList.set(url);
        }
      });
  }
}
