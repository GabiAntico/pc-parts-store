import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { injectTexts } from '../../shared/language/language';
import { CATALOG_TEXTS } from './catalog-texts';

@Component({
  selector: 'app-stock-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span
    class="inline-flex items-center gap-1.5 text-sm font-medium"
    [class]="
      stock() <= 0
        ? 'text-zinc-500 dark:text-zinc-400'
        : stock() <= 3
          ? 'text-amber-700 dark:text-amber-400'
          : 'text-emerald-700 dark:text-emerald-400'
    "
    ><span aria-hidden="true" class="size-2 rounded-full bg-current"></span
    >{{ texts().stock(stock()) }}</span
  >`,
})
export class StockBadge {
  readonly stock = input.required<number>();
  protected readonly texts = injectTexts(CATALOG_TEXTS);
}
