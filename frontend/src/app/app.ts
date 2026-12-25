import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { BackToCatalog } from './layout/back-to-catalog';
import { SiteFooter } from './layout/site-footer';
import { LAYOUT_TEXTS } from './layout/layout-texts';
import { SiteHeader } from './layout/site-header';
import { injectTexts } from './shared/language/language';

@Component({
  selector: 'app-root',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, BackToCatalog, SiteHeader, SiteFooter],
  host: { class: 'flex min-h-dvh flex-col' },
  template: `
    <a
      href="#main"
      class="sr-only rounded-md bg-brand-600 px-3 py-2 text-white focus:not-sr-only focus:absolute focus:top-3 focus:left-3 focus:z-20"
      (click)="skip($event, main)"
      >{{ texts().skip }}</a
    >
    <app-site-header />
    <main
      #main
      id="main"
      tabindex="-1"
      class="mx-auto w-full max-w-6xl flex-1 px-4 py-10 outline-none"
    >
      <app-back-to-catalog />
      <router-outlet />
    </main>
    <app-site-footer />
  `,
})
export class App {
  protected readonly texts = injectTexts(LAYOUT_TEXTS);

  /** With <base href="/">, "#main" alone is the home page's: following it would leave any other page. */
  protected skip(event: Event, main: HTMLElement): void {
    event.preventDefault();
    main.focus();
  }
}
