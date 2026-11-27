import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { Router } from '@angular/router';
import { AdminApi } from '../../core/admin-api';
import { AuthService } from '../../core/auth';
import {
  API_BASE,
  DEFAULT_PAGE_SIZE,
  MAX_PAGE_SIZE,
  SECURITY_API_BASE,
} from '../../core/constants';
import { errorMessage } from '../../core/format';
import { OpenApiImportResult, Page, Route } from '../../core/models';
import { ToastService } from '../../core/toast';
import { Icon } from '../../shared/icon';
import { Modal } from '../../shared/modal';
import { Pager } from '../../shared/pager';
import { StatusDot } from '../../shared/status-dot';
import { ClientKeysDialog } from './client-keys-dialog';
import { OpenApiImportDialog } from './openapi-import-dialog';
import { CreatedSecret, ResourceConfig, RowActionDef } from './resource-config';
import { ResourceForm } from './resource-form';
import { RESOURCES } from './resources';
import { SecretDialog } from './secret-dialog';
import { SecurityLogin } from './security-login';

/** A row of any resource: its shape is described by the {@link ResourceConfig}. */
type Row = object;

/**
 * Generic page that lists, creates, edits and deletes the rows of a resource. The resource is
 * chosen by the `resource` route data and described by its {@link ResourceConfig}.
 */
@Component({
  selector: 'app-crud-page',
  imports: [
    Icon,
    Pager,
    StatusDot,
    ResourceForm,
    SecretDialog,
    Modal,
    SecurityLogin,
    ClientKeysDialog,
    OpenApiImportDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="mb-5">
      <p class="text-muted text-xs">Gateway administration</p>
      <h1 class="text-xl font-semibold">{{ config().title }}</h1>
      <p class="text-muted mt-1 max-w-3xl text-sm">{{ config().description }}</p>
    </header>

    <div class="mb-4 flex flex-wrap items-center gap-3">
      @if (!config().readOnly) {
        <button type="button" class="btn btn-primary" (click)="openCreate()">
          <app-icon name="plus" />
          New {{ config().singular }}
        </button>
      }
      @if (config().importOpenApi) {
        <button type="button" class="btn btn-outline" (click)="importOpen.set(true)">
          <app-icon name="upload" />
          Import OpenAPI
        </button>
      }

      <div class="relative min-w-52 flex-1 sm:max-w-sm">
        <span class="text-muted pointer-events-none absolute top-1/2 left-2.5 -translate-y-1/2">
          <app-icon name="search" />
        </span>
        <input
          class="field pr-8 pl-8"
          type="search"
          placeholder="Search in this page"
          aria-label="Search in this page"
          [value]="search()"
          (input)="search.set($any($event.target).value)"
        />
        @if (search()) {
          <button
            type="button"
            class="text-muted hover:text-fg absolute top-1/2 right-2 -translate-y-1/2"
            aria-label="Clear the search"
            (click)="search.set('')"
          >
            <app-icon name="x" [size]="14" />
          </button>
        }
      </div>

      <app-pager
        class="ml-auto"
        [page]="page()"
        [size]="size()"
        [total]="total()"
        (pageChange)="goToPage($event)"
        (sizeChange)="changeSize($event)"
      />
    </div>

    <div class="bg-surface border-line overflow-x-auto rounded border">
      <table class="w-full border-collapse text-sm">
        <thead class="border-line border-b">
          <tr>
            @if (config().details) {
              <th class="th w-10" scope="col"><span class="sr-only">Show endpoints</span></th>
            }
            @for (column of config().columns; track column.header) {
              <th class="th" scope="col">{{ column.header }}</th>
            }
            <th class="th text-right" scope="col"><span class="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (row of visibleRows(); track config().idOf(row)) {
            <tr class="border-line hover:bg-surface-2 border-b last:border-b-0">
              @if (config().details) {
                <td class="td w-10">
                  <button
                    type="button"
                    class="btn btn-ghost btn-icon"
                    [attr.aria-expanded]="isExpanded(row)"
                    [attr.aria-label]="
                      (isExpanded(row) ? 'Hide' : 'Show') +
                      ' the endpoints of ' +
                      config().rowLabel(row)
                    "
                    (click)="toggleExpanded(row)"
                  >
                    <app-icon [name]="isExpanded(row) ? 'chevron-down' : 'chevron-right'" />
                  </button>
                </td>
              }
              @for (column of config().columns; track column.header) {
                <td
                  class="td"
                  [class.font-mono]="column.kind === 'mono'"
                  [class.text-xs]="column.kind === 'mono'"
                >
                  @if (column.kind === 'status') {
                    <app-status
                      [tone]="column.tone ? column.tone(row) : 'ok'"
                      [label]="column.value(row)"
                    />
                  } @else {
                    {{ column.value(row) }}
                  }
                </td>
              }
              <td class="td text-right whitespace-nowrap">
                @for (action of config().rowActions ?? []; track action.id) {
                  <button
                    type="button"
                    class="btn btn-ghost btn-icon"
                    [attr.aria-label]="action.label + ' ' + config().rowLabel(row)"
                    [title]="action.label + ' ' + config().rowLabel(row)"
                    (click)="runAction(action, row)"
                  >
                    <app-icon [name]="action.icon" />
                  </button>
                }
                @if (!config().readOnly) {
                  <button
                    type="button"
                    class="btn btn-ghost btn-icon"
                    [attr.aria-label]="'Edit ' + config().rowLabel(row)"
                    (click)="openEdit(row)"
                  >
                    <app-icon name="pencil" />
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost btn-icon hover:text-danger"
                    [attr.aria-label]="'Delete ' + config().rowLabel(row)"
                    (click)="toDelete.set(row)"
                  >
                    <app-icon name="trash" />
                  </button>
                }
              </td>
            </tr>
            @if (isExpanded(row)) {
              <tr class="border-line bg-surface-2 border-b">
                <td class="td"></td>
                <td class="td" [attr.colspan]="config().columns.length + 1">
                  <ul class="space-y-1">
                    @for (line of config().details?.(row) ?? []; track $index) {
                      <li
                        class="flex items-center gap-3 text-sm"
                        [class.opacity-60]="line.tone === 'off'"
                      >
                        <span class="text-muted w-40 shrink-0 text-xs">{{ line.label }}</span>
                        <code class="font-mono text-xs">{{ line.text }}</code>
                        @if (line.extra) {
                          <span class="text-primary text-xs">{{ line.extra }}</span>
                        }
                        @if (line.tone === 'off') {
                          <span class="text-muted text-xs">disabled</span>
                        }
                      </li>
                    }
                  </ul>
                </td>
              </tr>
            }
          } @empty {
            <tr>
              <td
                class="text-muted px-4 py-10 text-center"
                [attr.colspan]="config().columns.length + (config().details ? 2 : 1)"
              >
                @if (loading()) {
                  Loading…
                } @else if (loadError()) {
                  <span class="text-danger">{{ loadError() }}</span>
                  <button type="button" class="btn btn-outline ml-3" (click)="load()">Retry</button>
                } @else if (search()) {
                  Nothing in this page matches "{{ search() }}".
                } @else if (config().readOnly) {
                  There are no entries yet.
                } @else {
                  There are no {{ config().title.toLowerCase() }} yet.
                  <button type="button" class="text-primary underline" (click)="openCreate()">
                    Create the first one
                  </button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (needsSecurityLogin()) {
      <app-security-login (cancelled)="goHome()" />
    }

    @if (formOpen()) {
      <app-resource-form
        [config]="config()"
        [row]="editing()"
        [routeNames]="routeNames()"
        (saved)="onSaved($event)"
        (cancelled)="formOpen.set(false)"
      />
    }

    @if (importOpen()) {
      <app-openapi-import-dialog (imported)="onImported($event)" (closed)="importOpen.set(false)" />
    }

    @if (secret(); as shown) {
      <app-secret-dialog [secret]="shown" (closed)="secret.set(null)" />
    }

    @if (keysOf(); as clientId) {
      <app-client-keys-dialog [clientId]="clientId" (closed)="keysOf.set(null)" />
    }

    @if (toDelete(); as row) {
      <app-modal title="Delete {{ config().singular }}" (closed)="toDelete.set(null)">
        <p>
          Delete <strong>{{ config().rowLabel(row) }}</strong>? This cannot be undone.
        </p>
        <div footer class="flex gap-2">
          <button type="button" class="btn btn-ghost" (click)="toDelete.set(null)">Cancel</button>
          <button
            type="button"
            class="btn btn-danger"
            [disabled]="deleting()"
            (click)="confirmDelete(row)"
          >
            {{ deleting() ? 'Deleting…' : 'Delete' }}
          </button>
        </div>
      </app-modal>
    }

    @if (toRotate(); as row) {
      <app-modal title="Rotate the secret" (closed)="toRotate.set(null)">
        <p>
          Generate a new secret for <strong>{{ config().rowLabel(row) }}</strong>? The current
          secret stops working immediately, so the application that uses it must be updated with the
          new one.
        </p>
        <div footer class="flex gap-2">
          <button type="button" class="btn btn-ghost" (click)="toRotate.set(null)">Cancel</button>
          <button
            type="button"
            class="btn btn-danger"
            [disabled]="rotating()"
            (click)="confirmRotate(row)"
          >
            {{ rotating() ? 'Rotating…' : 'Rotate the secret' }}
          </button>
        </div>
      </app-modal>
    }
  `,
})
export class CrudPage {
  /** Key of the resource to manage (route data). */
  readonly resource = input.required<string>();

  /** When present (`?create=1`) the create dialog is opened. */
  readonly create = input<string>();

  protected readonly config = computed<ResourceConfig>(() => RESOURCES[this.resource()]);

  protected readonly rows = signal<Row[]>([]);
  protected readonly total = signal(0);
  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_PAGE_SIZE);
  protected readonly search = signal('');
  protected readonly loading = signal(false);
  protected readonly loadError = signal<string | null>(null);
  protected readonly routeNames = signal<string[]>([]);

  protected readonly formOpen = signal(false);
  protected readonly editing = signal<Row | null>(null);
  protected readonly toDelete = signal<Row | null>(null);
  protected readonly deleting = signal(false);
  protected readonly toRotate = signal<Row | null>(null);
  protected readonly rotating = signal(false);
  protected readonly keysOf = signal<string | null>(null);
  protected readonly secret = signal<CreatedSecret | null>(null);
  protected readonly importOpen = signal(false);
  private readonly expanded = signal<ReadonlySet<string>>(new Set());

  private readonly api = inject(AdminApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  /** Whether the resource lives in the security API, which has its own credentials. */
  protected readonly isSecurityResource = computed(() => this.config().base === SECURITY_API_BASE);

  /** The security API needs credentials the console does not have (yet, or they were rejected). */
  protected readonly needsSecurityLogin = computed(
    () => this.isSecurityResource() && !this.auth.securityConnected(),
  );

  /** Rows of the current page that match the search text. */
  protected readonly visibleRows = computed(() => {
    const term = this.search().trim().toLowerCase();
    if (!term) {
      return this.rows();
    }
    const config = this.config();
    return this.rows().filter((row) =>
      config.columns.some((column) => column.value(row).toLowerCase().includes(term)),
    );
  });

  private securityWasConnected = this.auth.securityConnected();

  constructor() {
    // Reload everything when the user moves to another resource (the component is reused)
    effect(() => {
      this.resource();
      untracked(() => {
        this.rows.set([]);
        this.total.set(0);
        this.page.set(0);
        this.search.set('');
        this.formOpen.set(false);
        this.keysOf.set(null);
        this.loadRouteNames();
        this.load();
      });
    });

    // Load the page as soon as the credentials of the security API are accepted
    effect(() => {
      const connected = this.auth.securityConnected();
      untracked(() => {
        if (connected && !this.securityWasConnected && this.isSecurityResource()) {
          this.load();
        }
        this.securityWasConnected = connected;
      });
    });

    effect(() => {
      if (this.create() !== undefined) {
        untracked(() => {
          this.openCreate();
          void this.router.navigate([], { queryParams: { create: null }, replaceUrl: true });
        });
      }
    });
  }

  protected load(): void {
    const config = this.config();
    if (this.isSecurityResource() && !this.auth.securityConnected()) {
      // The dialog that asks for the credentials is shown; the page loads when they are accepted
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.loadError.set(null);
    this.api
      .list<Row>(config.path, { page: this.page(), size: this.size() }, config.base ?? API_BASE)
      .subscribe({
        next: (result: Page<Row>) => {
          // The last page can disappear after a deletion: go back to the new last page
          if (result.content.length === 0 && result.totalElements > 0 && this.page() > 0) {
            this.page.set(Math.max(0, result.totalPages - 1));
            this.load();
            return;
          }
          this.rows.set(result.content);
          this.total.set(result.totalElements);
          this.loading.set(false);
        },
        error: (err: unknown) => {
          this.loading.set(false);
          this.rows.set([]);
          this.loadError.set(errorMessage(err));
        },
      });
  }

  protected isExpanded(row: Row): boolean {
    return this.expanded().has(String(this.config().idOf(row)));
  }

  protected toggleExpanded(row: Row): void {
    const id = String(this.config().idOf(row));
    const next = new Set(this.expanded());
    if (!next.delete(id)) {
      next.add(id);
    }
    this.expanded.set(next);
  }

  protected goToPage(page: number): void {
    this.page.set(page);
    this.load();
  }

  protected changeSize(size: number): void {
    this.size.set(size);
    this.page.set(0);
    this.load();
  }

  protected goHome(): void {
    void this.router.navigateByUrl('/');
  }

  protected openCreate(): void {
    if (this.config().readOnly) {
      return;
    }
    this.editing.set(null);
    this.formOpen.set(true);
  }

  protected openEdit(row: Row): void {
    this.editing.set(row);
    this.formOpen.set(true);
  }

  protected onSaved(result: unknown): void {
    const config = this.config();
    const wasEditing = this.editing() !== null;
    this.formOpen.set(false);
    this.toast.success(`The ${config.singular} was ${wasEditing ? 'updated' : 'created'}.`);
    this.secret.set(wasEditing ? null : (config.createdSecret?.(result) ?? null));
    this.loadRouteNames();
    this.load();
  }

  protected onImported(result: OpenApiImportResult): void {
    this.importOpen.set(false);
    const skipped = result.skippedRoutes.length;
    this.toast.success(
      `${result.createdRoutes.length} ${result.createdRoutes.length === 1 ? 'route' : 'routes'} created` +
        (skipped ? `, ${skipped} skipped.` : '.'),
    );
    this.loadRouteNames();
    this.load();
  }

  protected confirmDelete(row: Row): void {
    const config = this.config();
    this.deleting.set(true);
    this.api.remove(config.path, config.idOf(row), config.base ?? API_BASE).subscribe({
      next: () => {
        this.deleting.set(false);
        this.toDelete.set(null);
        this.toast.success(`The ${config.singular} was deleted.`);
        this.load();
      },
      error: (err: unknown) => {
        this.deleting.set(false);
        this.toDelete.set(null);
        this.toast.error(errorMessage(err));
      },
    });
  }

  /** Runs one of the extra actions of a row. */
  protected runAction(action: RowActionDef, row: Row): void {
    if (action.id === 'rotate-secret') {
      this.toRotate.set(row);
    } else {
      this.keysOf.set(String(this.config().idOf(row)));
    }
  }

  protected confirmRotate(row: Row): void {
    const config = this.config();
    this.rotating.set(true);
    this.api
      .action<unknown>(config.path, config.idOf(row), 'rotate-secret', config.base ?? API_BASE)
      .subscribe({
        next: (result) => {
          this.rotating.set(false);
          this.toRotate.set(null);
          this.toast.success('The secret was rotated.');
          this.secret.set(config.rotatedSecret?.(result) ?? null);
        },
        error: (err: unknown) => {
          this.rotating.set(false);
          this.toRotate.set(null);
          this.toast.error(errorMessage(err));
        },
      });
  }

  /** Loads the names of the routes, used by the route fields of the forms. */
  private loadRouteNames(): void {
    this.api.list<Route>('routes', { page: 0, size: MAX_PAGE_SIZE }).subscribe({
      next: (result) => this.routeNames.set(result.content.map((route) => route.name)),
      error: () => this.routeNames.set([]),
    });
  }
}
