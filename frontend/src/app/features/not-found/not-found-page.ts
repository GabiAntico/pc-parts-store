import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="max-w-xl">
      <p class="text-sm font-semibold text-brand-700 dark:text-brand-300">404</p>
      <h1 class="mt-2 text-3xl font-bold tracking-tight">Page not found</h1>
      <p class="mt-4 text-zinc-600 dark:text-zinc-400">This page does not exist, or it moved.</p>
      <a
        routerLink="/"
        class="mt-6 inline-block rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700"
        >Back to the store</a
      >
    </section>
  `,
})
export class NotFoundPage {}
