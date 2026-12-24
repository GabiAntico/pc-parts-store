import { ChangeDetectionStrategy, Component } from '@angular/core';

/** The landing page. The catalog replaces its placeholder (plan #1, PR 4). */
@Component({
  selector: 'app-home-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="max-w-2xl">
      <h1 class="text-4xl font-bold tracking-tight text-balance">Parts for your next build</h1>
      <p class="mt-4 text-lg text-zinc-600 dark:text-zinc-400">
        Processors, graphics cards, memory, storage and everything else a PC needs, priced in
        Argentine pesos.
      </p>
      <p
        class="mt-8 rounded-lg border border-dashed border-zinc-300 p-4 text-sm text-zinc-600 dark:border-zinc-700 dark:text-zinc-400"
      >
        The catalog is on its way.
      </p>
    </section>
  `,
})
export class HomePage {}
