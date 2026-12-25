import { ViewportScroller } from '@angular/common';
import { httpResource } from '@angular/common/http';
import {
  afterNextRender,
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  Injector,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink, Scroll } from '@angular/router';
import { filter } from 'rxjs';
import { injectTexts, Language } from '../../shared/language/language';
import { pageTitle } from '../../shared/store-title-strategy';
import { Category, isSort, PAGE_SIZE, ProductPage, Sort, SORTS } from './catalog-api';
import { CATALOG_TEXTS } from './catalog-texts';
import { ProductCard } from './product-card';

/**
 * The catalog: every product, or one category's, a page at a time. The category, the order and the page
 * live in the address (?category=…&sort=…&page=…), so a link or the back button shows the same list.
 */
@Component({
  selector: 'app-catalog-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, ProductCard],
  template: `
    @let text = texts();
    <div class="flex flex-col gap-8 md:flex-row">
      <nav [attr.aria-label]="text.categories" class="md:w-52 md:shrink-0">
        <h2 class="sr-only">{{ text.categories }}</h2>
        <ul
          class="flex gap-2 overflow-x-auto pb-2 md:flex-col md:gap-1 md:overflow-visible md:pb-0"
        >
          <li>
            <a
              routerLink="/"
              [attr.aria-current]="category() ? null : 'page'"
              [class]="linkClass(!category())"
              >{{ text.all }}</a
            >
          </li>
          @for (item of categories.value() ?? []; track item.slug) {
            <li>
              <a
                routerLink="/"
                [queryParams]="{ category: item.slug }"
                [attr.aria-current]="item.slug === category() ? 'page' : null"
                [class]="linkClass(item.slug === category())"
                >{{ item.name }}</a
              >
            </li>
          }
        </ul>
      </nav>

      <section class="min-w-0 flex-1" aria-labelledby="catalog-heading">
        <div class="flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 id="catalog-heading" class="text-3xl font-bold tracking-tight">{{ heading() }}</h1>
            @if (products.hasValue()) {
              <p class="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                {{ text.products(products.value().totalItems) }}
              </p>
            }
          </div>
          <label class="flex items-center gap-2 text-sm">
            <span class="text-zinc-600 dark:text-zinc-400">{{ text.sortBy }}</span>
            <select
              class="rounded-md border border-zinc-300 bg-white px-2 py-1.5 dark:border-zinc-700 dark:bg-zinc-900"
              (change)="sortBy($any($event.target).value)"
            >
              @for (option of sorts; track option) {
                <option [value]="option" [selected]="option === activeSort()">
                  {{ text.sorts[option] }}
                </option>
              }
            </select>
          </label>
        </div>

        @if (products.error()) {
          <div
            role="alert"
            class="mt-8 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200"
          >
            @if (categoryNotFound()) {
              <p>{{ text.noCategory }}</p>
              <a routerLink="/" class="mt-2 inline-block font-medium underline">{{
                text.seeAll
              }}</a>
            } @else {
              <p>{{ text.listFailed }}</p>
              <button type="button" class="mt-2 font-medium underline" (click)="products.reload()">
                {{ text.tryAgain }}
              </button>
            }
          </div>
        } @else if (products.hasValue()) {
          @let result = products.value();
          @if (result.items.length === 0) {
            <p class="mt-8 text-zinc-600 dark:text-zinc-400">{{ text.noProducts }}</p>
          } @else {
            <ul class="mt-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
              @for (product of result.items; track product.slug) {
                <li><app-product-card [product]="product" /></li>
              }
            </ul>
          }
          @if (result.totalPages > 1) {
            <nav
              [attr.aria-label]="text.pages"
              class="mt-8 flex items-center justify-between gap-4 text-sm"
            >
              @if (pageNumber() > 1) {
                <a
                  routerLink="/"
                  [queryParams]="{ page: pageNumber() - 1 }"
                  queryParamsHandling="merge"
                  rel="prev"
                  class="rounded-md border border-zinc-300 px-3 py-1.5 font-medium hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800"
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
                  routerLink="/"
                  [queryParams]="{ page: pageNumber() + 1 }"
                  queryParamsHandling="merge"
                  rel="next"
                  class="rounded-md border border-zinc-300 px-3 py-1.5 font-medium hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800"
                  >{{ text.next }}</a
                >
              } @else {
                <span></span>
              }
            </nav>
          }
        } @else {
          <ul
            class="mt-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-3"
            [attr.aria-label]="text.loadingList"
          >
            @for (placeholder of placeholders; track placeholder) {
              <li class="h-48 animate-pulse rounded-lg bg-zinc-200 dark:bg-zinc-800"></li>
            }
          </ul>
        }
      </section>
    </div>
  `,
})
export class CatalogPage {
  // Query parameters, bound by the router (withComponentInputBinding).
  readonly category = input<string>();
  readonly sort = input<string>();
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly language = inject(Language);

  protected readonly texts = injectTexts(CATALOG_TEXTS);

  protected readonly sorts = SORTS;
  /** As many as a page has, so the browser's back button finds the list as tall as it was. */
  protected readonly placeholders = Array.from({ length: PAGE_SIZE }, (_, index) => index);

  protected readonly activeSort = computed<Sort>(() => {
    const value = this.sort();
    return isSort(value) ? value : 'brand';
  });

  /** From 1; anything that is not a page number is the first page. */
  protected readonly pageNumber = computed(() => {
    const value = Number(this.page());
    return Number.isInteger(value) && value >= 1 ? value : 1;
  });

  protected readonly categories = httpResource<Category[]>(() => ({
    url: '/api/v1/categories',
    headers: this.language.headers(),
  }));

  protected readonly products = httpResource<ProductPage>(() => {
    const category = this.category();
    return {
      url: '/api/v1/products',
      params: {
        ...(category ? { category } : {}),
        sort: this.activeSort(),
        page: this.pageNumber() - 1,
        size: PAGE_SIZE,
      },
      headers: this.language.headers(),
    };
  });

  protected readonly heading = computed(() => {
    const slug = this.category();
    if (!slug) {
      return this.texts().all;
    }
    return (
      this.categories.value()?.find((item) => item.slug === slug)?.name ?? this.texts().catalog
    );
  });

  protected readonly categoryNotFound = computed(() => {
    const error = this.products.error() as { status?: number } | undefined;
    return error?.status === 404 && !!this.category();
  });

  constructor() {
    effect(() => this.title.setTitle(pageTitle(this.category() ? this.heading() : '')));
    this.keepScroll();
  }

  /**
   * The browser's back button returns to where the list was. The router scrolls there at once, but the list is
   * only as tall as it was when its products arrive, so the page does it again then.
   */
  private keepScroll(): void {
    const scroller = inject(ViewportScroller);
    const injector = inject(Injector);
    const position = signal<[number, number] | null>(null);
    this.router.events
      .pipe(
        filter((event) => event instanceof Scroll),
        takeUntilDestroyed(),
      )
      .subscribe((event) => position.set(event.position));
    effect(() => {
      const target = position();
      if (target && this.products.hasValue()) {
        position.set(null);
        afterNextRender(() => scroller.scrollToPosition(target), { injector });
      }
    });
  }

  protected sortBy(choice: string): void {
    void this.router.navigate([], {
      queryParams: { sort: choice === 'brand' ? null : choice, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected linkClass(active: boolean): string {
    const base = 'block rounded-md px-3 py-1.5 text-sm whitespace-nowrap';
    return active
      ? `${base} bg-brand-600 font-medium text-white`
      : `${base} text-zinc-700 hover:bg-zinc-200 dark:text-zinc-300 dark:hover:bg-zinc-800`;
  }
}
