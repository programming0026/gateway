import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/auth';
import { errorBody } from '../../core/format';
import { Modal } from '../../shared/modal';

/**
 * Asks for the credentials of the security server. It has its own administrator, so when the
 * credentials used to sign in are not valid there (or were rejected later) the pages that manage
 * OAuth2 clients ask for them here.
 */
@Component({
  selector: 'app-security-login',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal title="Connect to the security server" (closed)="cancelled.emit()">
      <form
        id="security-login"
        [formGroup]="form"
        (ngSubmit)="submit()"
        class="space-y-4"
        novalidate
      >
        <p class="text-muted text-sm">
          The OAuth2 clients are managed in the security server, which has its own administrator.
          Enter its credentials.
        </p>

        @if (error()) {
          <div role="alert" class="bg-danger-soft text-danger rounded px-3 py-2 text-sm">
            {{ error() }}
          </div>
        }

        <div>
          <label for="security-user" class="mb-1 block text-sm font-medium">User</label>
          <input
            id="security-user"
            class="field"
            type="text"
            formControlName="username"
            autocomplete="username"
          />
        </div>
        <div>
          <label for="security-password" class="mb-1 block text-sm font-medium">Password</label>
          <input
            id="security-password"
            class="field"
            type="password"
            formControlName="password"
            autocomplete="current-password"
          />
        </div>
      </form>

      <div footer class="flex gap-2">
        <button type="button" class="btn btn-ghost" (click)="cancelled.emit()">Cancel</button>
        <button
          type="submit"
          form="security-login"
          class="btn btn-primary"
          [disabled]="form.invalid || loading()"
        >
          {{ loading() ? 'Connecting…' : 'Connect' }}
        </button>
      </div>
    </app-modal>
  `,
})
export class SecurityLogin {
  /** Emitted when the user gives up connecting. */
  readonly cancelled = output<void>();

  protected readonly form = new FormGroup({
    username: new FormControl('admin', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly auth = inject(AuthService);

  protected submit(): void {
    if (this.form.invalid || this.loading()) {
      return;
    }
    const { username, password } = this.form.getRawValue();
    this.loading.set(true);
    this.error.set(null);
    this.auth.connectSecurity(username.trim(), password).subscribe({
      next: () => this.loading.set(false),
      error: (err: unknown) => {
        this.loading.set(false);
        this.form.controls.password.reset('');
        this.error.set(this.messageOf(err));
      },
    });
  }

  private messageOf(err: unknown): string {
    if (err instanceof HttpErrorResponse && err.status === 401) {
      return 'Wrong user or password.';
    }
    if (err instanceof HttpErrorResponse && err.status === 0) {
      return 'The security server cannot be reached.';
    }
    return errorBody(err)?.message ?? 'The connection failed. Try again.';
  }
}
