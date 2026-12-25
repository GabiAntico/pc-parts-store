import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { defineTexts, injectTexts } from '../../shared/language/language';

const TEXTS = defineTexts({
  en: {
    title: 'Page not found',
    why: 'This page does not exist, or it moved.',
    back: 'Back to the store',
  },
  es: {
    title: 'Página no encontrada',
    why: 'Esta página no existe, o cambió de lugar.',
    back: 'Volver a la tienda',
  },
});

@Component({
  selector: 'app-not-found-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="max-w-xl">
      <p class="text-sm font-semibold text-brand-700 dark:text-brand-300">404</p>
      <h1 class="mt-2 text-3xl font-bold tracking-tight">{{ texts().title }}</h1>
      <p class="mt-4 text-zinc-600 dark:text-zinc-400">{{ texts().why }}</p>
      <a
        routerLink="/"
        class="mt-6 inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700"
        >{{ texts().back }}</a
      >
    </section>
  `,
})
export class NotFoundPage {
  protected readonly texts = injectTexts(TEXTS);
}
