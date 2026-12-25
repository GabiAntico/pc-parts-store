import { effect, inject, Injectable, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { injectTexts } from './language/language';
import { PAGE_TITLES, PageTitleKey } from './page-titles';

export const STORE_NAME = 'PC Parts Store';

/** A page's title, followed by the store's name; the store's name alone without one. */
export function pageTitle(page: string): string {
  return page ? `${page} · ${STORE_NAME}` : STORE_NAME;
}

/**
 * Titles the pages whose route has a `title`, a key of PAGE_TITLES, in the store's language. A page whose title
 * comes from data, such as a product, has none in its route and sets its own.
 */
@Injectable()
export class StoreTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);
  private readonly titles = injectTexts(PAGE_TITLES);
  private readonly page = signal<PageTitleKey | undefined>(undefined);

  constructor() {
    super();
    effect(() => {
      const page = this.page();
      if (page) {
        this.title.setTitle(pageTitle(this.titles()[page]));
      }
    });
  }

  override updateTitle(snapshot: RouterStateSnapshot): void {
    this.page.set(this.buildTitle(snapshot) as PageTitleKey | undefined);
  }
}
