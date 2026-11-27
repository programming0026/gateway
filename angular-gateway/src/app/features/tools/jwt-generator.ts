import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { JWT_HS256_MIN_SECRET_BYTES, JWT_MAX_EXPIRY_DAYS } from '../../core/constants';
import {
  ExpiryUnit,
  GeneratedToken,
  generateHs256Token,
  isValidHs256Secret,
  lifetimeSeconds,
  parseExtraClaims,
  secretBytes,
} from '../../core/jwt';
import { Icon } from '../../shared/icon';

/** The key must have at least the bytes the gateway asks for. */
function secretLength(control: AbstractControl): ValidationErrors | null {
  const value = control.value as string;
  return !value || isValidHs256Secret(value) ? null : { secretLength: true };
}

/** The additional claims, when written, must be a JSON object that keeps the reserved claims. */
function extraClaims(control: AbstractControl): ValidationErrors | null {
  const result = parseExtraClaims(control.value as string);
  return 'error' in result ? { extraClaims: result.error } : null;
}

/**
 * Generates a JWT signed with HS256 for the routes that use that algorithm. The key is used in the
 * browser only (Web Crypto): it is not sent to any server and it is not stored.
 */
@Component({
  selector: 'app-jwt-generator',
  imports: [ReactiveFormsModule, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="mb-5">
      <p class="text-muted text-xs">Tools</p>
      <h1 class="text-xl font-semibold">JWT generator</h1>
      <p class="text-muted mt-1 max-w-3xl text-sm">
        Creates a token for a route that uses JWT with the HS256 algorithm: sign it with the key you
        set in that route (Security page). The tokens of the OAuth clients are not made here: the
        security server issues them (RS256).
      </p>
    </header>

    <div class="grid items-start gap-6 lg:grid-cols-2">
      <form
        [formGroup]="form"
        (ngSubmit)="generate()"
        class="bg-surface border-line space-y-4 rounded-md border p-5"
        novalidate
      >
        <p class="bg-primary-soft text-primary flex gap-2 rounded px-3 py-2 text-sm">
          <app-icon name="shield" class="mt-0.5" />
          <span>
            The key never leaves this page: the token is signed in your browser and nothing is sent
            or stored.
          </span>
        </p>

        <div>
          <label for="jwt-alg" class="mb-1 block text-sm font-medium">Algorithm (alg)</label>
          <select id="jwt-alg" class="field" formControlName="alg">
            <option value="HS256">HS256</option>
          </select>
          <p class="text-muted mt-1 text-xs">
            HS256 is the only symmetric algorithm the gateway accepts. RS256 tokens come from the
            OAuth clients.
          </p>
        </div>

        <div>
          <label for="jwt-secret" class="mb-1 block text-sm font-medium">
            Key of the route <span class="text-danger" aria-hidden="true">*</span>
          </label>
          <input
            id="jwt-secret"
            class="field"
            [type]="showKey() ? 'text' : 'password'"
            formControlName="secret"
            autocomplete="off"
            spellcheck="false"
            [attr.aria-invalid]="invalid('secret')"
          />
          <label class="mt-2 flex items-center gap-2 text-sm">
            <input type="checkbox" [checked]="showKey()" (change)="showKey.set(!showKey())" />
            Show the key
          </label>
          @if (form.controls.secret.errors?.['secretLength'] && form.controls.secret.dirty) {
            <p class="text-danger mt-1 text-xs" role="alert">
              The key needs at least {{ minBytes }} bytes (it has {{ bytes() }}).
            </p>
          } @else {
            <p class="text-muted mt-1 text-xs">
              The same key you wrote in the route, at least {{ minBytes }} bytes. It cannot be read
              back from the console.
            </p>
          }
        </div>

        <div>
          <label for="jwt-sub" class="mb-1 block text-sm font-medium">
            Subject (sub) <span class="text-danger" aria-hidden="true">*</span>
          </label>
          <input
            id="jwt-sub"
            class="field"
            type="text"
            formControlName="subject"
            autocomplete="off"
            maxlength="255"
            placeholder="my-user"
            [attr.aria-invalid]="invalid('subject')"
          />
          <p class="text-muted mt-1 text-xs">
            Who the token is for. The gateway does not check it.
          </p>
        </div>

        <div>
          <span class="mb-1 block text-sm font-medium">Expires in (exp)</span>
          <div class="flex gap-2">
            <input
              id="jwt-amount"
              class="field w-28"
              type="number"
              min="1"
              formControlName="amount"
              aria-label="Amount"
              [attr.aria-invalid]="invalid('amount')"
            />
            <select class="field" formControlName="unit" aria-label="Unit">
              <option value="minutes">minutes</option>
              <option value="hours">hours</option>
              <option value="days">days</option>
            </select>
          </div>
          @if (form.controls.amount.errors || lifetime() === null) {
            <p class="text-danger mt-1 text-xs" role="alert">
              Use a whole number from 1 up to {{ maxDays }} days.
            </p>
          } @else {
            <p class="text-muted mt-1 text-xs">
              The gateway requires an expiration. The token will stop working on: {{ preview() }}
            </p>
          }
        </div>

        <div>
          <label for="jwt-extra" class="mb-1 block text-sm font-medium">
            Additional claims (optional, JSON)
          </label>
          <textarea
            id="jwt-extra"
            class="field font-mono"
            rows="3"
            formControlName="extra"
            spellcheck="false"
            placeholder='{"role": "reader"}'
            [attr.aria-invalid]="invalid('extra')"
          ></textarea>
          @if (form.controls.extra.errors?.['extraClaims']; as problem) {
            <p class="text-danger mt-1 text-xs" role="alert">{{ problem }}</p>
          } @else {
            <p class="text-muted mt-1 text-xs">
              Anything else the token should carry. sub, exp and iat come from the form.
            </p>
          }
        </div>

        <div class="flex gap-2">
          <button type="submit" class="btn btn-primary" [disabled]="form.invalid || busy()">
            <app-icon name="key" />
            {{ busy() ? 'Signing…' : 'Generate token' }}
          </button>
          <button type="button" class="btn btn-ghost" (click)="clear()">Clear</button>
        </div>

        @if (failure()) {
          <p class="bg-danger-soft text-danger rounded px-3 py-2 text-sm" role="alert">
            {{ failure() }}
          </p>
        }
      </form>

      <section class="bg-surface border-line space-y-4 rounded-md border p-5" aria-live="polite">
        @if (result(); as generated) {
          <div>
            <div class="mb-1 flex items-center justify-between">
              <h2 class="text-sm font-semibold">Token</h2>
              <button type="button" class="btn btn-outline" (click)="copy(generated.token)">
                <app-icon [name]="copied() ? 'check' : 'copy'" />
                {{ copied() ? 'Copied' : 'Copy' }}
              </button>
            </div>
            <code
              class="border-line-strong bg-surface-2 block rounded border p-2 font-mono text-xs break-all select-all"
              data-testid="jwt-token"
              >{{ generated.token }}</code
            >
            @if (copyFailed()) {
              <p class="text-muted mt-1 text-xs" role="status">
                The browser did not allow copying: select the token and press Ctrl+C.
              </p>
            }
            <p class="text-muted mt-1 text-xs">
              Valid until: {{ generated.expiresAt.toLocaleString() }}
            </p>
          </div>

          <div>
            <h2 class="mb-1 text-sm font-semibold">Use it</h2>
            <pre
              class="border-line-strong bg-surface-2 overflow-x-auto rounded border p-2 font-mono text-xs"
            >
curl -H 'Authorization: Bearer &lt;token&gt;' http://localhost:8080/&lt;route&gt;/...</pre>
          </div>

          <div class="grid gap-3 sm:grid-cols-2">
            <div>
              <h2 class="mb-1 text-sm font-semibold">Header</h2>
              <pre
                class="border-line-strong bg-surface-2 overflow-x-auto rounded border p-2 font-mono text-xs"
                >{{ pretty(generated.header) }}</pre>
            </div>
            <div>
              <h2 class="mb-1 text-sm font-semibold">Payload</h2>
              <pre
                class="border-line-strong bg-surface-2 overflow-x-auto rounded border p-2 font-mono text-xs"
                >{{ pretty(generated.payload) }}</pre>
            </div>
          </div>
        } @else {
          <p class="text-muted text-sm">
            Fill in the form and press <strong>Generate token</strong>: it appears here, with what
            it carries.
          </p>
        }
      </section>
    </div>
  `,
})
export class JwtGenerator {
  protected readonly minBytes = JWT_HS256_MIN_SECRET_BYTES;
  protected readonly maxDays = JWT_MAX_EXPIRY_DAYS;

  protected readonly form = new FormGroup({
    alg: new FormControl('HS256', { nonNullable: true }),
    secret: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, secretLength],
    }),
    subject: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(255)],
    }),
    amount: new FormControl(1, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(1)],
    }),
    unit: new FormControl<ExpiryUnit>('hours', { nonNullable: true }),
    extra: new FormControl('', { nonNullable: true, validators: [extraClaims] }),
  });

  protected readonly result = signal<GeneratedToken | null>(null);
  protected readonly showKey = signal(false);
  protected readonly busy = signal(false);
  protected readonly failure = signal<string | null>(null);
  protected readonly copied = signal(false);
  protected readonly copyFailed = signal(false);

  /** Bytes of the key, to tell the user how far from the minimum they are. */
  protected bytes(): number {
    return secretBytes(this.form.controls.secret.value);
  }

  /** The lifetime in seconds, or null when the amount is not valid. */
  protected lifetime(): number | null {
    const { amount, unit } = this.form.getRawValue();
    return lifetimeSeconds(Number(amount), unit);
  }

  /** The moment the token would stop working if it were generated now. */
  protected preview(): string {
    const seconds = this.lifetime();
    return seconds === null ? '' : new Date(Date.now() + seconds * 1000).toLocaleString();
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.dirty || control.touched);
  }

  protected pretty(value: unknown): string {
    return JSON.stringify(value, null, 2);
  }

  protected async generate(): Promise<void> {
    const lifetime = this.lifetime();
    if (this.form.invalid || lifetime === null || this.busy()) {
      this.form.markAllAsTouched();
      return;
    }
    const { secret, subject, extra } = this.form.getRawValue();
    const claims = parseExtraClaims(extra);
    if ('error' in claims) {
      return;
    }
    this.busy.set(true);
    this.failure.set(null);
    this.copied.set(false);
    this.copyFailed.set(false);
    try {
      this.result.set(await generateHs256Token(secret, subject.trim(), lifetime, claims.claims));
    } catch {
      // Web Crypto is only available in secure contexts (https or localhost)
      this.result.set(null);
      this.failure.set(
        'The token could not be signed. The browser only allows it on https or on localhost.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  protected async copy(token: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(token);
      this.copied.set(true);
      this.copyFailed.set(false);
    } catch {
      this.copied.set(false);
      this.copyFailed.set(true);
    }
  }

  /** Empties the form and the token: the key does not stay on the page. */
  protected clear(): void {
    this.form.reset({ alg: 'HS256', amount: 1, unit: 'hours' });
    this.result.set(null);
    this.failure.set(null);
    this.copied.set(false);
    this.copyFailed.set(false);
    this.showKey.set(false);
  }
}
