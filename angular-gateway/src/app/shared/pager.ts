import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { PAGE_SIZES } from '../core/constants';
import { Icon } from './icon';

/** Range label of a page, e.g. "1 - 7 of 482" ("0 of 0" when empty). Pages are zero based. */
export function pageRangeLabel(page: number, size: number, total: number): string {
  if (total === 0) {
    return '0 of 0';
  }
  const first = page * size + 1;
  const last = Math.min(total, (page + 1) * size);
  return `${first} - ${last} of ${total}`;
}

/** Page range label, page size selector and previous/next buttons. */
@Component({
  selector: 'app-pager',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex items-center gap-3' },
  template: `
    <label class="text-muted flex items-center gap-1 text-xs">
      <span class="sr-only">Rows per page</span>
      <span class="text-fg">{{ label() }}</span>
      <select
        class="text-fg cursor-pointer rounded border-0 bg-transparent py-1 pr-1 text-xs"
        aria-label="Rows per page"
        [value]="size()"
        (change)="sizeChange.emit(+$any($event.target).value)"
      >
        @for (option of sizes; track option) {
          <option [value]="option" [selected]="option === size()">{{ option }} / page</option>
        }
      </select>
    </label>
    <div class="border-line-strong flex overflow-hidden rounded border">
      <button
        type="button"
        class="btn btn-ghost btn-icon rounded-none"
        aria-label="Previous page"
        [disabled]="page() <= 0"
        (click)="pageChange.emit(page() - 1)"
      >
        <app-icon name="chevron-left" />
      </button>
      <button
        type="button"
        class="btn btn-ghost btn-icon border-line-strong rounded-none border-l"
        aria-label="Next page"
        [disabled]="page() >= lastPage()"
        (click)="pageChange.emit(page() + 1)"
      >
        <app-icon name="chevron-right" />
      </button>
    </div>
  `,
})
export class Pager {
  /** Zero based current page. */
  readonly page = input.required<number>();

  /** Page size. */
  readonly size = input.required<number>();

  /** Total number of items. */
  readonly total = input.required<number>();

  /** Emitted with the new zero based page. */
  readonly pageChange = output<number>();

  /** Emitted with the new page size. */
  readonly sizeChange = output<number>();

  protected readonly sizes = PAGE_SIZES;

  protected readonly label = computed(() => pageRangeLabel(this.page(), this.size(), this.total()));

  protected readonly lastPage = computed(() =>
    Math.max(0, Math.ceil(this.total() / this.size()) - 1),
  );
}
