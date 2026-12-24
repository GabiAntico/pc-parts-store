import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Cart } from '../features/cart/cart';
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
        <div class="flex items-center gap-2">
          <a
            routerLink="/cart"
            class="relative rounded-md p-2 text-zinc-700 hover:bg-zinc-100 dark:text-zinc-300 dark:hover:bg-zinc-800"
            [attr.aria-label]="cartLabel()"
          >
            <svg
              aria-hidden="true"
              viewBox="0 0 24 24"
              class="size-6"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <circle cx="9" cy="20" r="1.25" />
              <circle cx="18" cy="20" r="1.25" />
              <path
                d="M2.5 3.5h2.6l2.3 11.2a1.5 1.5 0 0 0 1.5 1.2h8.6a1.5 1.5 0 0 0 1.5-1.2L21 7.5H6"
              />
            </svg>
            @if (cart.count() > 0) {
              <span
                aria-hidden="true"
                class="absolute -top-0.5 -right-0.5 grid min-w-5 place-items-center rounded-full bg-brand-600 px-1 text-xs font-semibold text-white"
                >{{ cart.count() }}</span
              >
            }
          </a>
          <app-theme-toggle />
        </div>
      </div>
    </header>
  `,
})
export class SiteHeader {
  protected readonly storeName = STORE_NAME;
  protected readonly cart = inject(Cart);

  protected readonly cartLabel = computed(() => {
    const count = this.cart.count();
    return count === 0 ? 'Cart, empty' : `Cart, ${count} ${count === 1 ? 'item' : 'items'}`;
  });
}
