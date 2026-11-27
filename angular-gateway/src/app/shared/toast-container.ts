import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ToastService } from '../core/toast';
import { Icon } from './icon';

/** Shows the pending notifications in the bottom right corner. */
@Component({
  selector: 'app-toasts',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="fixed right-4 bottom-4 z-[60] flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2"
      aria-live="polite"
    >
      @for (toast of toasts.toasts(); track toast.id) {
        <div
          class="bg-surface shadow-pop flex items-start gap-3 rounded border border-l-4 px-3 py-2.5 text-sm"
          [class.border-ok]="toast.kind === 'success'"
          [class.border-danger]="toast.kind === 'error'"
          [attr.role]="toast.kind === 'error' ? 'alert' : 'status'"
        >
          <span
            [class.text-ok]="toast.kind === 'success'"
            [class.text-danger]="toast.kind === 'error'"
            class="mt-0.5"
          >
            <app-icon [name]="toast.kind === 'success' ? 'check' : 'alert'" />
          </span>
          <span class="flex-1 break-words">{{ toast.message }}</span>
          <button
            type="button"
            class="text-muted hover:text-fg"
            aria-label="Dismiss"
            (click)="toasts.dismiss(toast.id)"
          >
            <app-icon name="x" [size]="14" />
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastContainer {
  protected readonly toasts = inject(ToastService);
}
