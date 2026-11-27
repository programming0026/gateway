import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  viewChild,
} from '@angular/core';
import { Icon } from './icon';

/**
 * Dialog over the page. The content goes in the body; the buttons go in an element with the
 * `footer` attribute. It is closed with the X button or with Escape (never by clicking outside,
 * so a form is not lost by accident).
 */
@Component({
  selector: 'app-modal',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown.escape)': 'closed.emit()' },
  template: `
    <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-2 sm:p-4">
      <div
        #panel
        role="dialog"
        aria-modal="true"
        tabindex="-1"
        [attr.aria-label]="title()"
        class="bg-surface border-line shadow-pop flex max-h-full w-full flex-col rounded-md border"
        [class]="widthClass()"
      >
        <div class="border-line flex shrink-0 items-center justify-between border-b px-5 py-3">
          <h2 class="text-base font-semibold">{{ title() }}</h2>
          <button
            type="button"
            class="btn btn-ghost btn-icon"
            aria-label="Close"
            (click)="closed.emit()"
          >
            <app-icon name="x" />
          </button>
        </div>
        <div class="min-h-0 flex-1 overflow-y-auto overscroll-contain px-5 py-4">
          <ng-content />
        </div>
        <div class="border-line flex shrink-0 justify-end gap-2 border-t px-5 py-3">
          <ng-content select="[footer]" />
        </div>
      </div>
    </div>
  `,
})
export class Modal {
  /** Title of the dialog. */
  readonly title = input.required<string>();

  /** Tailwind max width class of the panel. */
  readonly widthClass = input('max-w-lg');

  /** Emitted when the user asks to close the dialog. */
  readonly closed = output<void>();

  private readonly panel = viewChild.required<ElementRef<HTMLElement>>('panel');

  constructor() {
    afterNextRender(() => this.panel().nativeElement.focus());
  }
}
