import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AdminSession, SIGN_IN_PATH } from './admin-session';

/** What every page of the back office has around it: where it is, who is signed in, and the way out. */
@Component({
  selector: 'app-admin-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, RouterOutlet],
  template: `
    <div
      class="mb-8 flex flex-wrap items-center justify-between gap-x-6 gap-y-2 border-b border-zinc-200 pb-4 text-sm dark:border-zinc-800"
    >
      <nav aria-label="Back office" class="flex items-center gap-4">
        <span class="font-semibold">Back office</span>
        <a
          routerLink="/admin/orders"
          class="font-medium text-brand-700 hover:underline dark:text-brand-300"
          >Orders</a
        >
      </nav>
      <div class="flex items-center gap-4">
        @if (session.username(); as username) {
          <span class="text-zinc-600 dark:text-zinc-400">Signed in as {{ username }}</span>
        }
        <button
          type="button"
          class="font-medium underline disabled:opacity-60"
          [disabled]="leaving()"
          (click)="signOut()"
        >
          Sign out
        </button>
      </div>
      @if (failed()) {
        <p role="alert" class="w-full font-medium text-red-700 dark:text-red-400">
          You are still signed in: the store could not be reached. Try again in a moment.
        </p>
      }
    </div>
    <router-outlet />
  `,
})
export class AdminShell {
  protected readonly session = inject(AdminSession);
  private readonly router = inject(Router);

  protected readonly leaving = signal(false);
  protected readonly failed = signal(false);

  protected signOut(): void {
    this.leaving.set(true);
    this.failed.set(false);
    this.session.signOut().subscribe({
      next: () => void this.router.navigateByUrl(SIGN_IN_PATH),
      error: () => {
        this.leaving.set(false);
        this.failed.set(true);
      },
    });
  }
}
