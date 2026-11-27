import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  inject,
  input,
  signal,
} from '@angular/core';
import { Icon } from './icon';

/** An entry of a {@link DropdownMenu}. */
export interface MenuItem {
  label: string;
  description?: string;
  badge?: string;
  action: () => void;
}

/** Primary button that opens a list of actions, each with a short description. */
@Component({
  selector: 'app-menu',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'relative inline-block',
    '(document:click)': 'closeOnOutsideClick($event)',
    '(document:keydown.escape)': 'open.set(false)',
  },
  template: `
    <button
      type="button"
      class="btn btn-primary"
      aria-haspopup="menu"
      [attr.aria-expanded]="open()"
      (click)="open.set(!open())"
    >
      {{ label() }}
      <app-icon name="chevron-down" [size]="14" />
    </button>

    @if (open()) {
      <div
        role="menu"
        class="bg-surface border-line-strong shadow-pop absolute left-0 z-40 mt-1 w-72 overflow-hidden rounded border"
      >
        @for (item of items(); track item.label) {
          <button
            type="button"
            role="menuitem"
            class="hover:bg-surface-2 border-line block w-full border-b px-4 py-3 text-left last:border-b-0"
            (click)="select(item)"
          >
            <span class="flex items-center gap-2">
              <span class="text-fg text-[0.95rem]">{{ item.label }}</span>
              @if (item.badge) {
                <span
                  class="bg-primary text-primary-fg rounded px-1.5 text-[0.65rem] leading-4 font-semibold"
                  >{{ item.badge }}</span
                >
              }
            </span>
            @if (item.description) {
              <span class="text-muted mt-0.5 block text-xs">{{ item.description }}</span>
            }
          </button>
        }
      </div>
    }
  `,
})
export class DropdownMenu {
  /** Text of the button. */
  readonly label = input.required<string>();

  /** Entries of the menu. */
  readonly items = input.required<MenuItem[]>();

  protected readonly open = signal(false);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected select(item: MenuItem): void {
    this.open.set(false);
    item.action();
  }

  protected closeOnOutsideClick(event: Event): void {
    if (this.open() && !this.host.nativeElement.contains(event.target as Node)) {
      this.open.set(false);
    }
  }
}
