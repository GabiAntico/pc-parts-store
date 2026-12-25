import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  inject,
  Injector,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { injectTexts } from '../../shared/language/language';
import { INVALID_CREDENTIALS, NOT_CONFIGURED, TOO_MANY_ATTEMPTS } from './admin-api';
import { AdminSession } from './admin-session';
import { ADMIN_TEXTS, Message } from './admin-texts';

const field =
  'mt-1 block w-full rounded-md border border-zinc-300 bg-white px-3 py-2 dark:border-zinc-700 dark:bg-zinc-900';

@Component({
  selector: 'app-sign-in-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule],
  template: `
    @let text = texts();
    <section class="mx-auto max-w-sm">
      <h1 class="text-3xl font-bold tracking-tight">{{ text.backOffice }}</h1>
      <p class="mt-2 text-zinc-600 dark:text-zinc-400">
        {{ text.signInNote }}
      </p>

      <form [formGroup]="form" (ngSubmit)="signIn()" class="mt-6 space-y-4">
        <div>
          <label for="username" class="font-medium">{{ text.username }}</label>
          <input
            id="username"
            formControlName="username"
            autocomplete="username"
            autocapitalize="none"
            required
            [class]="field"
          />
        </div>
        <div>
          <label for="password" class="font-medium">{{ text.password }}</label>
          <input
            id="password"
            type="password"
            formControlName="password"
            autocomplete="current-password"
            required
            [class]="field"
          />
        </div>
        @if (failure(); as message) {
          <p
            #failureMessage
            role="alert"
            tabindex="-1"
            class="text-sm font-medium text-red-700 dark:text-red-400"
          >
            {{ message(text) }}
          </p>
        }
        <button
          type="submit"
          class="w-full rounded-md bg-brand-600 px-4 py-2 font-medium text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60"
          [disabled]="sending()"
        >
          {{ sending() ? text.signingIn : text.signIn }}
        </button>
      </form>
    </section>
  `,
})
export class SignInPage {
  /** The page that asked to sign in first (?returnUrl=…). */
  readonly returnUrl = input<string>();

  private readonly session = inject(AdminSession);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);

  protected readonly texts = injectTexts(ADMIN_TEXTS);
  protected readonly field = field;
  protected readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });
  protected readonly sending = signal(false);
  protected readonly failure = signal<Message | undefined>(undefined);
  private readonly failureMessage = viewChild<ElementRef<HTMLElement>>('failureMessage');

  protected signIn(): void {
    if (this.sending()) {
      return;
    }
    if (this.form.invalid) {
      this.fail((text) => text.missingCredentials);
      return;
    }
    this.sending.set(true);
    this.failure.set(undefined);
    const { username, password } = this.form.getRawValue();
    this.session.signIn(username, password).subscribe({
      next: () => void this.router.navigateByUrl(this.destination(), { replaceUrl: true }),
      error: (error: HttpErrorResponse) => {
        this.sending.set(false);
        this.form.controls.password.reset();
        this.fail(explain(error));
      },
    });
  }

  /** Only a page of the back office: the address could say anything. */
  private destination(): string {
    const url = this.returnUrl();
    return url?.startsWith('/admin/') ? url : '/admin/orders';
  }

  private fail(message: Message): void {
    this.failure.set(message);
    afterNextRender(() => this.failureMessage()?.nativeElement.focus(), {
      injector: this.injector,
    });
  }
}

function explain(error: HttpErrorResponse): Message {
  switch ((error.error as { code?: string } | null)?.code) {
    case INVALID_CREDENTIALS:
      return (text) => text.wrongCredentials;
    case TOO_MANY_ATTEMPTS: {
      const seconds = Number(error.headers.get('Retry-After'));
      const minutes = Math.max(1, Math.ceil(seconds / 60));
      return (text) => text.tooManyAttempts(minutes);
    }
    case NOT_CONFIGURED:
      return (text) => text.notConfigured;
    default:
      return (text) => text.signInUnreachable;
  }
}
