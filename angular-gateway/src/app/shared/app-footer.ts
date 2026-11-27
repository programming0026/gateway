import { ChangeDetectionStrategy, Component } from '@angular/core';
import { APP_VERSION } from '../core/version';

/**
 * Footer of every page: the copyright, centered, and the version of the console (the one of
 * `package.json`) on the right. The empty first column keeps the text in the middle.
 */
@Component({
  selector: 'app-footer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <footer
      class="text-muted border-line grid grid-cols-[1fr_auto_1fr] items-center gap-x-4 border-t px-4 py-3 text-xs sm:px-6"
    >
      <span aria-hidden="true"></span>
      <span data-testid="app-copyright">Gateway &bull; Copyright &copy; {{ year }}</span>
      <span class="justify-self-end" data-testid="app-version">v{{ version }}</span>
    </footer>
  `,
})
export class AppFooter {
  protected readonly year: number = new Date().getFullYear();
  protected readonly version: string = APP_VERSION;
}
