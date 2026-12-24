import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { OrderStatus } from '../checkout/order-api';
import { STATUS_LABELS } from './admin-api';

const waiting = 'bg-amber-100 text-amber-900 dark:bg-amber-950 dark:text-amber-200';
const good = 'bg-emerald-100 text-emerald-900 dark:bg-emerald-950 dark:text-emerald-200';
const bad = 'bg-red-100 text-red-900 dark:bg-red-950 dark:text-red-200';
const done = 'bg-zinc-200 text-zinc-800 dark:bg-zinc-800 dark:text-zinc-200';

const COLORS: Readonly<Record<OrderStatus, string>> = {
  awaiting_payment: waiting,
  payment_pending: waiting,
  paid: 'bg-brand-100 text-brand-700 dark:bg-brand-700 dark:text-white',
  payment_failed: bad,
  shipped: good,
  cancelled: done,
  partially_refunded: done,
  refunded: done,
};

/** An order's status, in words; the color only helps to find it. */
@Component({
  selector: 'app-status-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span
    class="inline-block rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap"
    [class]="color()"
    >{{ label() }}</span
  >`,
})
export class StatusBadge {
  readonly status = input.required<OrderStatus>();

  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
  protected readonly color = computed(() => COLORS[this.status()]);
}
