import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AdminApi } from '../../core/admin-api';
import { DEFAULT_PAGE_SIZE, MAX_PAGE_SIZE } from '../../core/constants';
import { errorMessage } from '../../core/format';
import {
  ApiKey,
  IpRangeRule,
  RateLimit,
  RequiredHeader,
  Route,
  RouteSecurity,
} from '../../core/models';
import { DropdownMenu, MenuItem } from '../../shared/dropdown-menu';
import { Icon } from '../../shared/icon';
import { Pager } from '../../shared/pager';
import { StatusDot } from '../../shared/status-dot';
import { OverviewData, OverviewFilter, buildGroups, matchesGroup } from './overview-model';

/** Routes of the gateway grouped with their rules (security, rate limit, API keys, IP rules and headers). */
@Component({
  selector: 'app-overview',
  imports: [Icon, Pager, StatusDot, DropdownMenu, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="mb-5">
      <p class="text-muted text-xs">Gateway administration</p>
      <h1 class="text-xl font-semibold">API administration</h1>
      <p class="text-muted mt-1 max-w-3xl text-sm">
        Every route of the gateway with the rules that protect it. Expand a route to see them; use
        the pages of the menu to manage each kind of rule.
      </p>
    </header>

    <div class="mb-1 flex flex-wrap items-center gap-3">
      <app-menu label="Manage" [items]="menuItems" />
      <button type="button" class="btn btn-outline" [disabled]="loading()" (click)="load()">
        Refresh
      </button>

      <div class="relative min-w-52 flex-1 sm:max-w-sm">
        <span class="text-muted pointer-events-none absolute top-1/2 left-2.5 -translate-y-1/2">
          <app-icon name="search" />
        </span>
        <input
          class="field pr-8 pl-8"
          type="search"
          placeholder="Search routes and rules"
          aria-label="Search routes and rules"
          [value]="search()"
          (input)="setSearch($any($event.target).value)"
        />
        @if (search()) {
          <button
            type="button"
            class="text-muted hover:text-fg absolute top-1/2 right-2 -translate-y-1/2"
            aria-label="Clear the search"
            (click)="setSearch('')"
          >
            <app-icon name="x" [size]="14" />
          </button>
        }
      </div>

      <app-pager
        class="ml-auto"
        [page]="page()"
        [size]="size()"
        [total]="filtered().length"
        (pageChange)="page.set($event)"
        (sizeChange)="changeSize($event)"
      />
    </div>

    <div class="mb-3 flex gap-4 pl-1 text-xs" role="tablist" aria-label="Filter routes">
      @for (tab of tabs; track tab.value) {
        <button
          type="button"
          role="tab"
          class="py-1.5"
          [class.text-primary]="filter() === tab.value"
          [class.font-semibold]="filter() === tab.value"
          [class.text-muted]="filter() !== tab.value"
          [attr.aria-selected]="filter() === tab.value"
          (click)="setFilter(tab.value)"
        >
          {{ tab.label }}
        </button>
      }
    </div>

    @if (data()?.truncated) {
      <p class="bg-surface-3 text-muted mb-3 rounded px-3 py-2 text-xs" role="status">
        Only the first {{ maxItems }} items of each resource are loaded here. Use the pages of the
        menu to see all of them.
      </p>
    }

    <div class="bg-surface border-line overflow-x-auto rounded border">
      <table class="w-full border-collapse text-sm">
        <thead>
          <tr>
            <th class="th" scope="col">Name</th>
            <th class="th" scope="col">Rule</th>
            <th class="th" scope="col">Status</th>
            <th class="th" scope="col">Details</th>
            <th class="th" scope="col">Creation date</th>
          </tr>
        </thead>
        @for (group of pageGroups(); track group.key) {
          <tbody class="border-line border-t">
            <tr class="bg-surface-2">
              <td class="td" colspan="4">
                <button
                  type="button"
                  class="flex items-center gap-2 text-left"
                  [attr.aria-expanded]="isExpanded(group.key)"
                  (click)="toggle(group.key)"
                >
                  <app-icon
                    [name]="isExpanded(group.key) ? 'chevron-down' : 'chevron-right'"
                    [size]="14"
                  />
                  <span class="font-medium">{{ group.name }}</span>
                  <span class="text-muted font-mono text-xs">{{ group.subtitle }}</span>
                  @if (group.secured) {
                    <span
                      class="bg-primary-soft text-primary rounded px-1.5 text-[0.65rem] leading-4 font-semibold"
                      >SECURED</span
                    >
                  }
                </button>
              </td>
              <td class="td text-muted text-right whitespace-nowrap">
                {{ group.rules.length }} {{ group.rules.length === 1 ? 'rule' : 'rules' }}
              </td>
            </tr>
            @if (isExpanded(group.key)) {
              @for (rule of group.rules; track rule.key) {
                <tr class="border-line border-t">
                  <td class="td"></td>
                  <td class="td pl-6">
                    <a class="text-primary hover:underline" [routerLink]="rule.link">{{
                      rule.type
                    }}</a>
                  </td>
                  <td class="td">
                    <app-status
                      [tone]="rule.active ? 'ok' : 'warn'"
                      [label]="rule.active ? 'Active' : 'Inactive'"
                    />
                  </td>
                  <td class="td font-mono text-xs">{{ rule.detail }}</td>
                  <td class="td text-muted whitespace-nowrap">{{ rule.created }}</td>
                </tr>
              } @empty {
                <tr class="border-line border-t">
                  <td class="td"></td>
                  <td class="td text-muted pl-6" colspan="4">
                    No rules yet: requests to this route are not restricted.
                  </td>
                </tr>
              }
            }
          </tbody>
        } @empty {
          <tbody>
            <tr>
              <td class="text-muted px-4 py-10 text-center" colspan="5">
                @if (loading()) {
                  Loading…
                } @else if (loadError()) {
                  <span class="text-danger">{{ loadError() }}</span>
                  <button type="button" class="btn btn-outline ml-3" (click)="load()">Retry</button>
                } @else if (search() || filter() !== 'all') {
                  No route matches the filters.
                } @else {
                  There are no routes yet.
                  <a
                    class="text-primary underline"
                    routerLink="/routes"
                    [queryParams]="{ create: 1 }"
                    >Create the first one</a
                  >
                }
              </td>
            </tr>
          </tbody>
        }
      </table>
    </div>
  `,
})
export class Overview {
  protected readonly maxItems = MAX_PAGE_SIZE;

  protected readonly tabs: { value: OverviewFilter; label: string }[] = [
    { value: 'all', label: 'All' },
    { value: 'secured', label: 'Secured' },
    { value: 'open', label: 'Open' },
  ];

  protected readonly menuItems: MenuItem[] = [
    this.createItem('New route', 'Expose a new service through the gateway', '/routes'),
    this.createItem(
      'New OAuth client',
      'Register an application that gets access tokens for some routes',
      '/oauth-clients',
    ),
    this.createItem('New API key', 'Generate a key for a route', '/api-keys'),
    this.createItem(
      'New security configuration',
      'Require an API key or a JWT on a route',
      '/route-securities',
    ),
    this.createItem('New rate limit', 'Limit the requests per second of a route', '/rate-limits'),
    this.createItem(
      'New IP rule',
      'Allow or block an IP address or a CIDR range',
      '/ip-range-rules',
    ),
    this.createItem(
      'New required header',
      'Reject requests that miss a header',
      '/required-headers',
    ),
  ];

  protected readonly data = signal<OverviewData | null>(null);
  protected readonly loading = signal(false);
  protected readonly loadError = signal<string | null>(null);
  protected readonly search = signal('');
  protected readonly filter = signal<OverviewFilter>('all');
  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_PAGE_SIZE);
  private readonly expanded = signal<ReadonlySet<string>>(new Set());

  protected readonly groups = computed(() => {
    const data = this.data();
    return data ? buildGroups(data) : [];
  });

  protected readonly filtered = computed(() =>
    this.groups().filter((group) => matchesGroup(group, this.filter(), this.search())),
  );

  protected readonly pageGroups = computed(() => {
    const start = this.page() * this.size();
    return this.filtered().slice(start, start + this.size());
  });

  private readonly api = inject(AdminApi);
  private readonly router = inject(Router);

  constructor() {
    effect(() => untracked(() => this.load()));
  }

  protected load(): void {
    const options = { page: 0, size: MAX_PAGE_SIZE };
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin({
      routes: this.api.list<Route>('routes', options),
      securities: this.api.list<RouteSecurity>('route-securities', options),
      rateLimits: this.api.list<RateLimit>('rate-limits', options),
      apiKeys: this.api.list<ApiKey>('api-keys', options),
      ipRules: this.api.list<IpRangeRule>('ip-range-rules', options),
      headers: this.api.list<RequiredHeader>('required-headers', options),
    }).subscribe({
      next: (result) => {
        this.data.set({
          routes: result.routes.content,
          securities: result.securities.content,
          rateLimits: result.rateLimits.content,
          apiKeys: result.apiKeys.content,
          ipRules: result.ipRules.content,
          headers: result.headers.content,
          truncated: Object.values(result).some((list) => list.totalElements > list.content.length),
        });
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.loadError.set(errorMessage(err));
      },
    });
  }

  protected setSearch(value: string): void {
    this.search.set(value);
    this.page.set(0);
  }

  protected setFilter(value: OverviewFilter): void {
    this.filter.set(value);
    this.page.set(0);
  }

  protected changeSize(size: number): void {
    this.size.set(size);
    this.page.set(0);
  }

  protected isExpanded(key: string): boolean {
    return this.expanded().has(key);
  }

  protected toggle(key: string): void {
    this.expanded.update((current) => {
      const next = new Set(current);
      if (!next.delete(key)) {
        next.add(key);
      }
      return next;
    });
  }

  private createItem(label: string, description: string, path: string): MenuItem {
    return {
      label,
      description,
      action: () => void this.router.navigate([path], { queryParams: { create: 1 } }),
    };
  }
}
