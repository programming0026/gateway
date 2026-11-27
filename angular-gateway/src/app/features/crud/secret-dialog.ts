import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { Icon } from '../../shared/icon';
import { Modal } from '../../shared/modal';
import { CreatedSecret } from './resource-config';

/** Shows a secret (for example a new API key) that cannot be retrieved later, with a copy button. */
@Component({
  selector: 'app-secret-dialog',
  imports: [Modal, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [title]="secret().title" (closed)="closed.emit()">
      <div class="space-y-3">
        <p class="text-sm">{{ secret().label }}</p>
        <div class="border-line-strong bg-surface-2 flex items-center gap-2 rounded border p-2">
          <code class="flex-1 font-mono text-sm break-all select-all" data-testid="secret-value">{{
            secret().value
          }}</code>
          <button type="button" class="btn btn-outline" (click)="copy()">
            <app-icon [name]="copied() ? 'check' : 'copy'" />
            {{ copied() ? 'Copied' : 'Copy' }}
          </button>
        </div>
        @if (copyFailed()) {
          <p class="text-muted text-xs" role="status">
            The browser did not allow copying automatically: select the key and press Ctrl+C.
          </p>
        }
        <p class="bg-danger-soft text-danger flex gap-2 rounded px-3 py-2 text-sm" role="alert">
          <app-icon name="alert" class="mt-0.5" />
          <span>{{ secret().note }}</span>
        </p>
      </div>
      <div footer>
        <button type="button" class="btn btn-primary" (click)="closed.emit()">
          I have copied it
        </button>
      </div>
    </app-modal>
  `,
})
export class SecretDialog {
  /** Secret to show. */
  readonly secret = input.required<CreatedSecret>();

  /** Emitted when the dialog is closed. */
  readonly closed = output<void>();

  protected readonly copied = signal(false);
  protected readonly copyFailed = signal(false);

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.secret().value);
      this.copied.set(true);
      this.copyFailed.set(false);
    } catch {
      // The clipboard is not available (insecure context, permission denied): the value can still be selected by hand.
      this.copied.set(false);
      this.copyFailed.set(true);
    }
  }
}
