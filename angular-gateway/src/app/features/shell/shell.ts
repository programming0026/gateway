import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';
import { AuthService } from '../../core/auth';
import { AppFooter } from '../../shared/app-footer';
import { Icon, IconName } from '../../shared/icon';
import { ThemeToggle } from '../../shared/theme-toggle';
import { RESOURCE_LIST } from '../crud/resources';

/** An entry of the side navigation. */
interface NavItem {
  path: string;
  label: string;
  icon: IconName;
}

/** Layout of the signed in area: side navigation, top bar and the page. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, ThemeToggle, AppFooter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex min-h-screen">
      <!-- Navigation: fixed column on large screens, drawer on small ones -->
      @if (menuOpen()) {
        <div
          class="fixed inset-0 z-30 bg-black/40 lg:hidden"
          (click)="menuOpen.set(false)"
          aria-hidden="true"
        ></div>
      }
      <nav
        class="bg-surface border-line fixed inset-y-0 left-0 z-40 flex w-60 -translate-x-full flex-col border-r transition-transform lg:static lg:translate-x-0"
        [class.translate-x-0]="menuOpen()"
        aria-label="Main navigation"
      >
        <div class="border-line flex h-14 items-center gap-3 border-b px-4">
          <span class="bg-primary text-primary-fg flex size-8 items-center justify-center rounded">
            <app-icon name="route" [size]="18" />
          </span>
          <span class="font-semibold">Gateway Admin</span>
        </div>

        <ul class="flex-1 space-y-0.5 overflow-y-auto p-3">
          @for (item of items(); track item.path) {
            <li>
              <a
                class="text-muted hover:bg-surface-3 hover:text-fg flex items-center gap-3 rounded px-3 py-2"
                [routerLink]="item.path"
                routerLinkActive="!bg-primary-soft !text-primary font-medium"
                [routerLinkActiveOptions]="{ exact: true }"
                (click)="menuOpen.set(false)"
              >
                <app-icon [name]="item.icon" [size]="18" />
                {{ item.label }}
              </a>
            </li>
          }
        </ul>
      </nav>

      <div class="flex min-w-0 flex-1 flex-col">
        <header
          class="bg-surface border-line sticky top-0 z-20 flex h-14 items-center gap-2 border-b px-4"
        >
          <button
            type="button"
            class="btn btn-ghost btn-icon lg:hidden"
            aria-label="Open the menu"
            (click)="menuOpen.set(true)"
          >
            <app-icon name="menu" [size]="20" />
          </button>
          <span class="flex-1"></span>
          <app-theme-toggle />
          <span class="text-muted hidden px-2 text-sm sm:inline">{{ auth.username() }}</span>
          <button type="button" class="btn btn-ghost" (click)="auth.logout()">
            <app-icon name="logout" />
            Sign out
          </button>
        </header>

        <main class="flex-1 p-4 sm:p-6">
          <router-outlet />
        </main>

        <app-footer />
      </div>
    </div>
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly menuOpen = signal(false);

  /** The pages of the navigation; the ones for administrators only are hidden from the other users. */
  protected readonly items = computed<NavItem[]>(() => [
    { path: '/', label: 'Overview', icon: 'layout' },
    { path: '/jwt-generator', label: 'JWT generator', icon: 'key' },
    ...RESOURCE_LIST.filter((resource) => !resource.adminOnly || this.auth.isAdmin()).map(
      (resource) => ({
        path: `/${resource.key}`,
        label: resource.title,
        icon: resource.icon,
      }),
    ),
  ]);

  constructor() {
    // Close the drawer after every navigation
    inject(Router)
      .events.pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.menuOpen.set(false));
  }
}
