import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth';
import { errorBody } from '../../core/format';
import { AppFooter } from '../../shared/app-footer';
import { Icon } from '../../shared/icon';
import { ThemeToggle } from '../../shared/theme-toggle';

/** Fewest and most characters of a password (the same rule as the API). */
const PASSWORD_MIN = 8;
const PASSWORD_MAX = 72;

/** The new password and its confirmation must be the same. */
function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const newPassword = group.get('newPassword')?.value as string;
  const confirm = group.get('confirm')?.value as string;
  return newPassword === confirm ? null : { mismatch: true };
}

/**
 * Sign in page of the console. It also lets a user change their password without being signed in:
 * the API checks the current one.
 */
@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, ThemeToggle, Icon, AppFooter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="relative flex min-h-screen items-center justify-center px-4">
      <div class="absolute top-4 right-4"><app-theme-toggle /></div>

      <main class="bg-surface border-line shadow-pop w-full max-w-sm rounded-md border p-8">
        <div class="mb-6 flex items-center gap-3">
          <span class="bg-primary text-primary-fg flex size-10 items-center justify-center rounded">
            <app-icon name="route" [size]="22" />
          </span>
          <div>
            <h1 class="text-lg leading-tight font-semibold">Gateway Admin</h1>
            <p class="text-muted text-xs">
              {{ changing() ? 'Change your password' : 'Sign in to manage the gateway' }}
            </p>
          </div>
        </div>

        @if (notice()) {
          <div role="status" class="bg-primary-soft text-primary mb-4 rounded px-3 py-2 text-sm">
            {{ notice() }}
          </div>
        }

        @if (!changing()) {
          <form [formGroup]="form" (ngSubmit)="submit()" class="space-y-4" novalidate>
            @if (error()) {
              <div role="alert" class="bg-danger-soft text-danger rounded px-3 py-2 text-sm">
                {{ error() }}
              </div>
            }

            <div>
              <label for="username" class="mb-1 block text-sm font-medium">User</label>
              <input
                id="username"
                class="field"
                type="text"
                formControlName="username"
                autocomplete="username"
                autofocus
              />
            </div>

            <div>
              <label for="password" class="mb-1 block text-sm font-medium">Password</label>
              <input
                id="password"
                class="field"
                type="password"
                formControlName="password"
                autocomplete="current-password"
              />
            </div>

            <button
              type="submit"
              class="btn btn-primary w-full"
              [disabled]="form.invalid || loading()"
            >
              {{ loading() ? 'Signing in…' : 'Sign in' }}
            </button>

            <button type="button" class="btn btn-ghost w-full" (click)="showChange()">
              Change password
            </button>
          </form>
        } @else {
          <form [formGroup]="changeForm" (ngSubmit)="submitChange()" class="space-y-4" novalidate>
            @if (error()) {
              <div role="alert" class="bg-danger-soft text-danger rounded px-3 py-2 text-sm">
                {{ error() }}
              </div>
            }

            <div>
              <label for="change-username" class="mb-1 block text-sm font-medium">User</label>
              <input
                id="change-username"
                class="field"
                type="text"
                formControlName="username"
                autocomplete="username"
              />
            </div>

            <div>
              <label for="current-password" class="mb-1 block text-sm font-medium">
                Current password
              </label>
              <input
                id="current-password"
                class="field"
                type="password"
                formControlName="currentPassword"
                autocomplete="current-password"
              />
            </div>

            <div>
              <label for="new-password" class="mb-1 block text-sm font-medium">New password</label>
              <input
                id="new-password"
                class="field"
                type="password"
                formControlName="newPassword"
                autocomplete="new-password"
                [attr.maxlength]="passwordMax"
              />
              <p class="text-muted mt-1 text-xs">
                {{ passwordMin }} to {{ passwordMax }} characters.
              </p>
            </div>

            <div>
              <label for="confirm-password" class="mb-1 block text-sm font-medium">
                Repeat the new password
              </label>
              <input
                id="confirm-password"
                class="field"
                type="password"
                formControlName="confirm"
                autocomplete="new-password"
                [attr.maxlength]="passwordMax"
              />
              @if (changeForm.errors?.['mismatch'] && changeForm.controls.confirm.dirty) {
                <p class="text-danger mt-1 text-xs" role="alert">The passwords do not match.</p>
              }
            </div>

            <button
              type="submit"
              class="btn btn-primary w-full"
              [disabled]="changeForm.invalid || loading()"
            >
              {{ loading() ? 'Changing…' : 'Change password' }}
            </button>

            <button type="button" class="btn btn-ghost w-full" (click)="showSignIn()">
              Back to sign in
            </button>
          </form>
        }
      </main>

      <app-footer class="absolute inset-x-0 bottom-0" />
    </div>
  `,
})
export class Login {
  protected readonly passwordMin = PASSWORD_MIN;
  protected readonly passwordMax = PASSWORD_MAX;

  protected readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  protected readonly changeForm = new FormGroup(
    {
      username: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
      currentPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
      newPassword: new FormControl('', {
        nonNullable: true,
        validators: [
          Validators.required,
          Validators.minLength(PASSWORD_MIN),
          Validators.maxLength(PASSWORD_MAX),
        ],
      }),
      confirm: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    },
    { validators: [passwordsMatch] },
  );

  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  /** Whether the change password form is shown instead of the sign in one. */
  protected readonly changing = signal(false);

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected showChange(): void {
    this.changeForm.reset({ username: this.form.controls.username.value });
    this.error.set(null);
    this.notice.set(null);
    this.changing.set(true);
  }

  protected showSignIn(): void {
    this.error.set(null);
    this.changing.set(false);
  }

  protected submit(): void {
    if (this.form.invalid || this.loading()) {
      return;
    }
    const { username, password } = this.form.getRawValue();
    this.loading.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.auth.login(username.trim(), password).subscribe({
      next: () => {
        this.loading.set(false);
        void this.router.navigateByUrl('/');
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.form.controls.password.reset('');
        this.error.set(this.messageOf(err));
      },
    });
  }

  protected submitChange(): void {
    if (this.changeForm.invalid || this.loading()) {
      return;
    }
    const { username, currentPassword, newPassword } = this.changeForm.getRawValue();
    this.loading.set(true);
    this.error.set(null);
    this.auth.changePassword(username.trim(), currentPassword, newPassword).subscribe({
      next: () => {
        this.loading.set(false);
        this.form.reset({ username: username.trim(), password: '' });
        this.changing.set(false);
        this.notice.set('The password was changed. Sign in with the new one.');
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.changeForm.controls.currentPassword.reset('');
        this.error.set(this.changeMessageOf(err));
      },
    });
  }

  private messageOf(err: unknown): string {
    if (err instanceof HttpErrorResponse && err.status === 401) {
      return 'Wrong user or password.';
    }
    if (err instanceof HttpErrorResponse && err.status === 0) {
      return 'The administration API cannot be reached.';
    }
    return errorBody(err)?.message ?? 'The sign in failed. Try again.';
  }

  private changeMessageOf(err: unknown): string {
    if (err instanceof HttpErrorResponse && err.status === 401) {
      return 'Wrong user or current password.';
    }
    if (err instanceof HttpErrorResponse && err.status === 0) {
      return 'The administration API cannot be reached.';
    }
    return errorBody(err)?.message ?? 'The password could not be changed. Try again.';
  }
}
