import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Coloured dot followed by a label, like the status column of the API tables. */
@Component({
  selector: 'app-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'inline-flex items-center gap-2' },
  template: `
    <span
      class="inline-block size-2 rounded-full"
      [class.bg-ok]="tone() === 'ok'"
      [class.bg-warn]="tone() === 'warn'"
      [class.bg-line-strong]="tone() === 'off'"
    ></span>
    <span>{{ label() }}</span>
  `,
})
export class StatusDot {
  /** Colour of the dot. */
  readonly tone = input<'ok' | 'warn' | 'off'>('ok');

  /** Text shown next to the dot. */
  readonly label = input.required<string>();
}
