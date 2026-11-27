import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ThemeService } from './core/theme';
import { ToastContainer } from './shared/toast-container';

/** Root component: the routed page and the notifications. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastContainer],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <router-outlet />
    <app-toasts />
  `,
})
export class App {
  // Created here so the saved theme is applied as soon as the application starts
  protected readonly theme = inject(ThemeService);
}
