import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi } from '../../core/admin-api';
import { errorMessage } from '../../core/format';
import {
  OpenApiImportMode,
  OpenApiImportRequest,
  OpenApiImportResult,
  OpenApiPlan,
} from '../../core/models';
import { Modal } from '../../shared/modal';
import { StatusDot } from '../../shared/status-dot';

/** Largest document the server accepts (5 MB). */
export const MAX_DOCUMENT_BYTES = 5_000_000;

/** Raw values of the import form. */
export interface ImportFormValue {
  source: 'url' | 'content';
  url: string;
  content: string;
  routePrefix: string;
  mode: OpenApiImportMode;
  namePrefix: string;
  targetUri: string;
  applySecurity: boolean;
  applyRequiredHeaders: boolean;
}

const orNull = (value: string): string | null => value.trim() || null;

/** Builds the request of the API from the form: only the chosen source is sent, empty texts are null. */
export function buildImportRequest(value: ImportFormValue): OpenApiImportRequest {
  return {
    url: value.source === 'url' ? orNull(value.url) : null,
    content: value.source === 'content' ? orNull(value.content) : null,
    routePrefix: orNull(value.routePrefix),
    mode: value.mode,
    namePrefix: orNull(value.namePrefix),
    targetUri: orNull(value.targetUri),
    applySecurity: value.applySecurity,
    applyRequiredHeaders: value.applyRequiredHeaders,
  };
}

/**
 * Creates routes from an OpenAPI (3.x) or Swagger (2.0) document. The user first sees what would be
 * created (the preview changes nothing) and then confirms.
 */
@Component({
  selector: 'app-openapi-import-dialog',
  imports: [ReactiveFormsModule, Modal, StatusDot],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal title="Import an OpenAPI document" widthClass="max-w-4xl" (closed)="closed.emit()">
      @if (plan(); as shown) {
        <div class="space-y-4">
          <p class="text-sm">
            <strong>{{ shown.title }}</strong>
            @if (shown.version) {
              <span class="text-muted"> {{ shown.version }}</span>
            }
            : {{ shown.newCount }} to create, {{ shown.skippedCount }} already exist.
          </p>

          @if (shown.warnings.length > 0) {
            <ul class="bg-surface-2 text-muted list-disc space-y-1 rounded px-6 py-2 text-xs">
              @for (warning of shown.warnings; track warning) {
                <li>{{ warning }}</li>
              }
            </ul>
          }

          <div class="border-line max-h-96 overflow-auto rounded border">
            <table class="w-full border-collapse text-sm">
              <thead class="border-line bg-surface sticky top-0 border-b">
                <tr>
                  <th class="th" scope="col">Route</th>
                  <th class="th" scope="col">Path</th>
                  <th class="th" scope="col">Methods</th>
                  <th class="th" scope="col">Security</th>
                  <th class="th" scope="col">Status</th>
                </tr>
              </thead>
              <tbody>
                @for (item of shown.items; track item.name + item.path + item.methods.join()) {
                  <tr class="border-line border-b align-top last:border-b-0">
                    <td class="td font-medium">{{ item.name }}</td>
                    <td class="td font-mono text-xs">
                      @if (item.endpoints.length) {
                        @for (
                          endpoint of item.endpoints;
                          track endpoint.path + endpoint.methods.join()
                        ) {
                          <div [class.opacity-60]="!endpoint.enabled">
                            {{ item.prefix }}{{ endpoint.path }}
                            <span class="text-muted font-sans">
                              {{
                                endpoint.methods.length
                                  ? endpoint.methods.join(', ')
                                  : 'all methods'
                              }}{{ endpoint.enabled ? '' : ' · disabled'
                              }}{{ endpoint.authMode === 'NONE' ? ' · public' : '' }}
                            </span>
                          </div>
                        }
                      } @else {
                        {{ item.path }}
                      }
                    </td>
                    <td class="td">
                      {{
                        item.endpoints.length
                          ? 'Per endpoint'
                          : item.methods.length
                            ? item.methods.join(', ')
                            : 'All'
                      }}
                    </td>
                    <td class="td">
                      {{ item.authMode ?? 'None' }}
                      @if (item.requiredHeaders.length) {
                        <div class="text-muted text-xs">
                          Headers: {{ item.requiredHeaders.join(', ') }}
                        </div>
                      }
                    </td>
                    <td class="td">
                      @if (item.status === 'NEW') {
                        <app-status
                          [tone]="item.enabled ? 'ok' : 'warn'"
                          [label]="item.enabled ? 'New' : 'New, disabled'"
                        />
                      } @else {
                        <app-status tone="warn" label="Exists: skipped" />
                      }
                      @for (note of item.notes; track note) {
                        <div class="text-muted mt-1 max-w-64 text-xs">{{ note }}</div>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      } @else {
        <form
          id="openapi-import"
          [formGroup]="form"
          (ngSubmit)="preview()"
          class="space-y-4"
          novalidate
        >
          <p class="text-muted text-sm">
            Turns the paths of an OpenAPI / Swagger document into routes. Nothing is created until
            you have seen the preview and confirm.
          </p>

          <fieldset class="flex gap-4 text-sm">
            <legend class="sr-only">Source of the document</legend>
            <label class="flex items-center gap-2">
              <input type="radio" value="url" formControlName="source" class="accent-primary" />
              Download from a URL
            </label>
            <label class="flex items-center gap-2">
              <input type="radio" value="content" formControlName="source" class="accent-primary" />
              Paste or upload
            </label>
          </fieldset>

          @if (form.controls.source.value === 'url') {
            <div>
              <label for="oa-url" class="mb-1 block text-sm font-medium">Document URL</label>
              <input
                id="oa-url"
                class="field"
                type="text"
                formControlName="url"
                placeholder="http://orders:8080/v3/api-docs"
                autocomplete="off"
                spellcheck="false"
              />
              <p class="text-muted mt-1 text-xs">
                The administration API downloads it. Addresses of the local network may need
                admin.openapi.allow-private-hosts.
              </p>
            </div>
          } @else {
            <div>
              <div class="mb-1 flex items-center justify-between gap-2">
                <label for="oa-content" class="block text-sm font-medium"
                  >Document (JSON or YAML)</label
                >
                <label class="btn btn-outline cursor-pointer text-xs">
                  Choose a file
                  <input
                    type="file"
                    class="sr-only"
                    accept=".json,.yaml,.yml,application/json"
                    (change)="readFile($event)"
                  />
                </label>
              </div>
              <textarea
                id="oa-content"
                class="field font-mono text-xs"
                rows="8"
                formControlName="content"
                spellcheck="false"
                placeholder="openapi: 3.0.0"
              ></textarea>
            </div>
          }

          <div class="grid gap-4 sm:grid-cols-2">
            <div>
              <label for="oa-prefix" class="mb-1 block text-sm font-medium">Route prefix</label>
              <input
                id="oa-prefix"
                class="field"
                type="text"
                formControlName="routePrefix"
                placeholder="/orders"
                autocomplete="off"
              />
              <p class="text-muted mt-1 text-xs">
                Path the API gets in the gateway; it is removed before calling the service.
              </p>
            </div>
            <div>
              <label for="oa-mode" class="mb-1 block text-sm font-medium">Routes</label>
              <select id="oa-mode" class="field" formControlName="mode">
                <option value="ENDPOINTS">One route with the operations as endpoints</option>
                <option value="PER_API">One route for the whole API (exposes everything)</option>
                <option value="PER_OPERATION">One route per operation</option>
              </select>
              <p class="text-muted mt-1 text-xs">
                Endpoints: only what the document declares is exposed, with one rate limit, security
                and CORS for the API. Per operation: each one can have its own.
              </p>
            </div>
            <div>
              <label for="oa-name" class="mb-1 block text-sm font-medium">Name prefix</label>
              <input
                id="oa-name"
                class="field"
                type="text"
                formControlName="namePrefix"
                placeholder="Title of the API"
                autocomplete="off"
              />
            </div>
            <div>
              <label for="oa-target" class="mb-1 block text-sm font-medium">Service to call</label>
              <input
                id="oa-target"
                class="field"
                type="text"
                formControlName="targetUri"
                placeholder="First server of the document"
                autocomplete="off"
              />
            </div>
          </div>

          <div class="space-y-1 text-sm">
            <label class="flex items-center gap-2">
              <input
                type="checkbox"
                formControlName="applySecurity"
                class="accent-primary size-4"
              />
              Create the API key security the document asks for
            </label>
            <label class="flex items-center gap-2">
              <input
                type="checkbox"
                formControlName="applyRequiredHeaders"
                class="accent-primary size-4"
              />
              Create the required headers the document asks for
            </label>
          </div>

          @if (error()) {
            <div role="alert" class="bg-danger-soft text-danger rounded px-3 py-2 text-sm">
              {{ error() }}
            </div>
          }
        </form>
      }

      <div footer class="flex gap-2">
        @if (plan(); as shown) {
          <button type="button" class="btn btn-ghost" (click)="back()">Back</button>
          <button
            type="button"
            class="btn btn-primary"
            [disabled]="shown.newCount === 0 || working()"
            (click)="runImport()"
          >
            {{
              working()
                ? 'Importing…'
                : 'Create ' + shown.newCount + (shown.newCount === 1 ? ' route' : ' routes')
            }}
          </button>
        } @else {
          <button type="button" class="btn btn-ghost" (click)="closed.emit()">Cancel</button>
          <button
            type="submit"
            form="openapi-import"
            class="btn btn-primary"
            [disabled]="!hasSource() || working()"
          >
            {{ working() ? 'Reading…' : 'Preview' }}
          </button>
        }
      </div>
      @if (plan() && error()) {
        <div footer-note role="alert" class="text-danger mt-2 text-sm">{{ error() }}</div>
      }
    </app-modal>
  `,
})
export class OpenApiImportDialog {
  /** Emitted with the result when the routes were created. */
  readonly imported = output<OpenApiImportResult>();

  /** Emitted when the dialog is closed. */
  readonly closed = output<void>();

  protected readonly form = new FormGroup({
    source: new FormControl<'url' | 'content'>('url', { nonNullable: true }),
    url: new FormControl('', { nonNullable: true }),
    content: new FormControl('', { nonNullable: true }),
    routePrefix: new FormControl('', {
      nonNullable: true,
      validators: [Validators.pattern(/^\/?([A-Za-z0-9._~-]+\/?)*$/)],
    }),
    mode: new FormControl<OpenApiImportMode>('ENDPOINTS', { nonNullable: true }),
    namePrefix: new FormControl('', { nonNullable: true }),
    targetUri: new FormControl('', { nonNullable: true }),
    applySecurity: new FormControl(true, { nonNullable: true }),
    applyRequiredHeaders: new FormControl(true, { nonNullable: true }),
  });

  protected readonly plan = signal<OpenApiPlan | null>(null);
  protected readonly working = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly api = inject(AdminApi);

  protected hasSource(): boolean {
    const value = this.form.getRawValue();
    return (value.source === 'url' ? value.url : value.content).trim().length > 0;
  }

  protected preview(): void {
    if (!this.hasSource() || this.form.invalid || this.working()) {
      return;
    }
    this.working.set(true);
    this.error.set(null);
    this.api
      .create<OpenApiPlan>('openapi-previews', buildImportRequest(this.form.getRawValue()))
      .subscribe({
        next: (plan) => {
          this.working.set(false);
          this.plan.set(plan);
        },
        error: (err: unknown) => {
          this.working.set(false);
          this.error.set(errorMessage(err));
        },
      });
  }

  protected back(): void {
    this.plan.set(null);
    this.error.set(null);
  }

  protected runImport(): void {
    if (this.working()) {
      return;
    }
    this.working.set(true);
    this.error.set(null);
    this.api
      .create<OpenApiImportResult>('openapi-imports', buildImportRequest(this.form.getRawValue()))
      .subscribe({
        next: (result) => {
          this.working.set(false);
          this.imported.emit(result);
        },
        error: (err: unknown) => {
          this.working.set(false);
          this.error.set(errorMessage(err));
        },
      });
  }

  protected readFile(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) {
      return;
    }
    if (file.size > MAX_DOCUMENT_BYTES) {
      this.error.set('The file is bigger than 5 MB.');
      return;
    }
    this.error.set(null);
    void file.text().then((text) => this.form.controls.content.setValue(text));
  }
}
