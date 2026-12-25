import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { injectTexts } from '../../shared/language/language';
import { MoneyPipe } from '../../shared/money';
import { ADMIN_ORDERS_URL, FILTERS, isFilter, OrderList } from './admin-api';
import { ADMIN_TEXTS } from './admin-texts';
import { StatusBadge } from './status-badge';

const pageLink =
  'rounded-md border border-zinc-300 px-3 py-1.5 font-medium hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800';

/** The store's orders, newest first. The filter and the page live in the address, as in the catalog. */
@Component({
  selector: 'app-admin-orders-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, MoneyPipe, RouterLink, StatusBadge],
  template: `
    @let text = texts();
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-3xl font-bold tracking-tight">{{ text.orders }}</h1>
        @if (orders.hasValue()) {
          <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            {{ text.orderCount(orders.value().totalItems) }}
          </p>
        }
      </div>
      <label class="flex items-center gap-2 text-sm">
        <span class="text-zinc-600 dark:text-zinc-400">{{ text.show }}</span>
        <select
          class="rounded-md border border-zinc-300 bg-white px-2 py-1.5 dark:border-zinc-700 dark:bg-zinc-900"
          (change)="filterBy($any($event.target).value)"
        >
          <option value="" [selected]="!filter()">{{ text.allOrders }}</option>
          @for (option of filters; track option) {
            <option [value]="option" [selected]="option === filter()">
              {{ option === 'conflict' ? text.conflict : text.statuses[option] }}
            </option>
          }
        </select>
      </label>
    </div>

    @if (orders.error()) {
      <div
        role="alert"
        class="mt-8 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
      >
        <p>{{ text.listFailed }}</p>
        <button type="button" class="mt-2 font-medium underline" (click)="orders.reload()">
          {{ text.tryAgain }}
        </button>
      </div>
    } @else if (orders.hasValue()) {
      @let result = orders.value();
      @if (result.items.length === 0) {
        <p class="mt-8 text-zinc-600 dark:text-zinc-400">{{ text.noOrders }}</p>
      } @else {
        <div
          class="mt-6 overflow-x-auto rounded-lg border border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-900"
        >
          <table class="w-full text-left text-sm">
            <thead
              class="border-b border-zinc-200 text-zinc-600 dark:border-zinc-800 dark:text-zinc-400"
            >
              <tr>
                <th scope="col" class="px-4 py-3 font-medium">{{ text.order }}</th>
                <th scope="col" class="px-4 py-3 font-medium">{{ text.status }}</th>
                <th scope="col" class="px-4 py-3 text-right font-medium">{{ text.total }}</th>
                <th scope="col" class="px-4 py-3 font-medium">{{ text.customer }}</th>
                <th scope="col" class="px-4 py-3 text-right font-medium">{{ text.units }}</th>
                <th scope="col" class="px-4 py-3 font-medium">{{ text.placed }}</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-zinc-200 dark:divide-zinc-800">
              @for (item of result.items; track item.id) {
                <tr>
                  <th scope="row" class="px-4 py-3 font-semibold whitespace-nowrap">
                    <a
                      [routerLink]="['/admin/orders', item.id]"
                      class="text-brand-700 hover:underline dark:text-brand-300"
                      >{{ item.number }}</a
                    >
                  </th>
                  <td class="px-4 py-3">
                    <app-status-badge [status]="item.status" />
                    @if (item.conflict) {
                      <span class="mt-1 block font-semibold text-red-700 dark:text-red-400">{{
                        text.conflict
                      }}</span>
                    }
                  </td>
                  <td class="px-4 py-3 text-right whitespace-nowrap tabular-nums">
                    {{ item.total | money }}
                    @if (item.refunded.amount > 0) {
                      <span class="block text-zinc-600 dark:text-zinc-400">{{
                        text.amountRefunded(item.refunded | money)
                      }}</span>
                    }
                  </td>
                  <td class="px-4 py-3">{{ item.customerName }}</td>
                  <td class="px-4 py-3 text-right tabular-nums">{{ item.units }}</td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <time [attr.datetime]="item.createdAt">{{
                      item.createdAt | date: 'd MMM y, HH:mm'
                    }}</time>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      @if (result.totalPages > 1) {
        <nav
          [attr.aria-label]="text.pages"
          class="mt-6 flex items-center justify-between gap-4 text-sm"
        >
          @if (pageNumber() > 1) {
            <a
              routerLink="/admin/orders"
              [queryParams]="{ page: pageNumber() - 1 }"
              queryParamsHandling="merge"
              rel="prev"
              [class]="pageLink"
              >{{ text.previous }}</a
            >
          } @else {
            <span></span>
          }
          <span class="text-zinc-600 dark:text-zinc-400">{{
            text.pageOf(pageNumber(), result.totalPages)
          }}</span>
          @if (pageNumber() < result.totalPages) {
            <a
              routerLink="/admin/orders"
              [queryParams]="{ page: pageNumber() + 1 }"
              queryParamsHandling="merge"
              rel="next"
              [class]="pageLink"
              >{{ text.next }}</a
            >
          } @else {
            <span></span>
          }
        </nav>
      }
    } @else {
      <div
        [attr.aria-label]="text.loadingList"
        class="mt-6 h-64 animate-pulse rounded-lg bg-zinc-200 dark:bg-zinc-800"
      ></div>
    }
  `,
})
export class OrdersPage {
  // Query parameters, bound by the router (withComponentInputBinding).
  readonly show = input<string>();
  readonly page = input<string>();

  private readonly router = inject(Router);

  protected readonly texts = injectTexts(ADMIN_TEXTS);
  protected readonly filters = FILTERS;
  protected readonly pageLink = pageLink;

  protected readonly filter = computed(() => {
    const value = this.show();
    return isFilter(value) ? value : undefined;
  });

  /** From 1; anything that is not a page number is the first page. */
  protected readonly pageNumber = computed(() => {
    const value = Number(this.page());
    return Number.isInteger(value) && value >= 1 ? value : 1;
  });

  protected readonly orders = httpResource<OrderList>(() => {
    const filter = this.filter();
    return {
      url: ADMIN_ORDERS_URL,
      params: {
        ...(filter === 'conflict' ? { conflict: true } : filter ? { status: filter } : {}),
        page: this.pageNumber() - 1,
      },
    };
  });

  protected filterBy(choice: string): void {
    void this.router.navigate([], { queryParams: { show: choice || null, page: null } });
  }
}
