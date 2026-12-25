import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectTexts } from '../shared/language/language';
import { LAYOUT_TEXTS } from './layout-texts';

@Component({
  selector: 'app-site-footer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    @let text = texts();
    <footer class="border-t border-zinc-200 dark:border-zinc-800">
      <p class="mx-auto max-w-6xl px-4 py-6 text-sm text-zinc-600 dark:text-zinc-400">
        {{ text.demo }}
        <a
          href="https://github.com/GabiAntico/payment-orchestrator"
          class="font-medium text-brand-700 underline-offset-2 hover:underline dark:text-brand-300"
          >{{ text.orchestrator }}</a
        >
        {{ text.testMode }}
        <a
          routerLink="/admin"
          class="font-medium text-brand-700 underline-offset-2 hover:underline dark:text-brand-300"
          >{{ text.backOffice }}</a
        >
      </p>
    </footer>
  `,
})
export class SiteFooter {
  protected readonly texts = injectTexts(LAYOUT_TEXTS);
}
