import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-site-footer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <footer class="border-t border-zinc-200 dark:border-zinc-800">
      <p class="mx-auto max-w-6xl px-4 py-6 text-sm text-zinc-600 dark:text-zinc-400">
        A demo store. Payments go through the
        <a
          href="https://github.com/GabiAntico/payment-orchestrator"
          class="font-medium text-brand-700 underline-offset-2 hover:underline dark:text-brand-300"
          >payment orchestrator</a
        >
        in test mode: use its test cards, never a real one.
        <a
          routerLink="/admin"
          class="font-medium text-brand-700 underline-offset-2 hover:underline dark:text-brand-300"
          >Back office</a
        >
      </p>
    </footer>
  `,
})
export class SiteFooter {}
