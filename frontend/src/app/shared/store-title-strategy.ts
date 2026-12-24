import { inject, Injectable } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';

export const STORE_NAME = 'PC Parts Store';

/** A page's title, as the strategy writes it: for pages whose title comes from data, such as a product. */
export function pageTitle(page: string): string {
  return page ? `${page} · ${STORE_NAME}` : STORE_NAME;
}

/** Each page's title, followed by the store's name; the store's name alone where a route has none. */
@Injectable()
export class StoreTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    const page = this.buildTitle(snapshot);
    this.title.setTitle(pageTitle(page ?? ''));
  }
}
