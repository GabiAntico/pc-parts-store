import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MoneyPipe } from '../../shared/money';
import { ProductSummary } from './catalog-api';
import { StockBadge } from './stock-badge';

@Component({
  selector: 'app-product-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MoneyPipe, StockBadge],
  template: `
    @let item = product();
    <article
      class="relative flex h-full flex-col rounded-lg border border-zinc-200 bg-white p-4 transition hover:border-brand-400 hover:shadow-sm dark:border-zinc-800 dark:bg-zinc-900 dark:hover:border-brand-500"
    >
      <p class="text-xs font-semibold tracking-wide text-zinc-500 uppercase dark:text-zinc-400">
        {{ item.brand }}
      </p>
      <h3 class="mt-1 font-semibold text-balance">
        <a [routerLink]="['/products', item.slug]" class="after:absolute after:inset-0">{{
          item.name
        }}</a>
      </h3>
      <ul class="mt-3 flex-1 space-y-1 text-sm text-zinc-600 dark:text-zinc-400">
        @for (spec of item.highlights; track spec.name) {
          <li>{{ spec.value }}</li>
        }
      </ul>
      <div class="mt-4 flex items-end justify-between gap-2">
        <p class="text-lg font-bold">{{ item.price | money }}</p>
        <app-stock-badge [stock]="item.stock" />
      </div>
    </article>
  `,
})
export class ProductCard {
  readonly product = input.required<ProductSummary>();
}
