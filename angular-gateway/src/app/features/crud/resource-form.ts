import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { AdminApi } from '../../core/admin-api';
import { errorMessage, fieldErrors } from '../../core/format';
import { Icon } from '../../shared/icon';
import { Modal } from '../../shared/modal';
import {
  EndpointFormValue,
  EndpointNumberField,
  blankEndpoint,
  hasOwnPolicy,
  publicPath,
  validateEndpoints,
} from './endpoints';
import { AutoFillState, INITIAL_AUTO_FILL_STATE, autoFillAction } from './autofill';
import { FieldDef, FormValue, ResourceConfig } from './resource-config';

/** Create/edit dialog of a resource. Its fields come from the {@link ResourceConfig}. */
@Component({
  selector: 'app-resource-form',
  imports: [ReactiveFormsModule, Modal, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [title]="title()" (closed)="cancelled.emit()">
      <form
        id="resource-form"
        [formGroup]="form"
        (ngSubmit)="submit()"
        novalidate
        class="space-y-4"
      >
        @if (error()) {
          <div role="alert" class="bg-danger-soft text-danger rounded px-3 py-2 text-sm">
            {{ error() }}
          </div>
        }

        @for (field of visibleFields(); track field.key) {
          <div>
            @if (field.type === 'checkbox') {
              <label class="flex cursor-pointer items-center gap-2">
                <input
                  type="checkbox"
                  class="accent-primary size-4"
                  [formControlName]="field.key"
                />
                <span>{{ field.label }}</span>
              </label>
            } @else {
              <label class="mb-1 block text-sm font-medium" [for]="'field-' + field.key">
                {{ field.label }}
                @if (field.required) {
                  <span class="text-danger" aria-hidden="true">*</span>
                }
              </label>

              @switch (field.type) {
                @case ('select') {
                  <select
                    class="field"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.aria-invalid]="invalid(field)"
                  >
                    @for (option of field.options; track option.value) {
                      <option [value]="option.value">{{ option.label }}</option>
                    }
                  </select>
                }
                @case ('route') {
                  <select
                    class="field"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.aria-invalid]="invalid(field)"
                  >
                    @if (field.allowEmpty) {
                      <option value="">All routes (global)</option>
                    } @else {
                      <option value="" disabled>Select a route…</option>
                    }
                    @for (name of routeNames(); track name) {
                      <option [value]="name">{{ name }}</option>
                    }
                  </select>
                }
                @case ('textarea') {
                  <textarea
                    class="field"
                    rows="4"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.placeholder]="placeholderOf(field)"
                    [attr.aria-invalid]="invalid(field)"
                    spellcheck="false"
                    autocomplete="off"
                  ></textarea>
                }
                @case ('routes') {
                  <div
                    class="border-line-strong bg-surface max-h-44 overflow-y-auto rounded border p-1"
                    role="group"
                    [attr.aria-label]="field.label"
                    [attr.aria-invalid]="invalid(field)"
                  >
                    @for (name of routeOptions(field); track name) {
                      <label
                        class="hover:bg-surface-2 flex cursor-pointer items-center gap-2 rounded px-2 py-1"
                      >
                        <input
                          type="checkbox"
                          class="accent-primary size-4"
                          [checked]="isRouteSelected(field, name)"
                          (change)="toggleRoute(field, name, $any($event.target).checked)"
                        />
                        <span>{{ name }}</span>
                      </label>
                    } @empty {
                      <p class="text-muted px-2 py-1 text-sm">There are no routes yet.</p>
                    }
                  </div>
                }
                @case ('endpoints') {
                  <div class="space-y-2" role="group" [attr.aria-label]="field.label">
                    @for (endpoint of endpointsOf(field); track $index; let position = $index) {
                      <div class="border-line-strong bg-surface-2 space-y-2 rounded border p-2">
                        <div class="flex items-center gap-2">
                          <input
                            class="field flex-1 font-mono text-xs"
                            type="text"
                            placeholder="/posts/**"
                            autocomplete="off"
                            spellcheck="false"
                            [value]="endpoint.path"
                            [attr.aria-label]="'Path of endpoint ' + (position + 1)"
                            (input)="setEndpointPath(field, position, $any($event.target).value)"
                          />
                          <label class="flex items-center gap-1 text-xs whitespace-nowrap">
                            <input
                              type="checkbox"
                              class="accent-primary size-4"
                              [checked]="endpoint.enabled"
                              [attr.aria-label]="'Endpoint ' + (position + 1) + ' enabled'"
                              (change)="
                                setEndpointEnabled(field, position, $any($event.target).checked)
                              "
                            />
                            Enabled
                          </label>
                          <button
                            type="button"
                            class="btn btn-ghost btn-icon hover:text-danger"
                            [attr.aria-label]="'Remove endpoint ' + (position + 1)"
                            (click)="removeEndpoint(field, position)"
                          >
                            <app-icon name="trash" />
                          </button>
                        </div>
                        <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
                          <span class="text-muted">Methods</span>
                          @for (method of field.options; track method.value) {
                            <label class="flex items-center gap-1">
                              <input
                                type="checkbox"
                                class="accent-primary size-3.5"
                                [checked]="endpoint.methods.includes(method.value)"
                                (change)="
                                  toggleEndpointMethod(
                                    field,
                                    position,
                                    method.value,
                                    $any($event.target).checked
                                  )
                                "
                              />
                              {{ method.label }}
                            </label>
                          }
                          <span class="text-muted">(none = all)</span>
                        </div>
                        @if (endpoint.path.trim()) {
                          <p class="text-muted font-mono text-xs">
                            {{ previewPath(endpoint.path) }}
                          </p>
                        }
                        <button
                          type="button"
                          class="text-primary flex items-center gap-1 text-xs underline"
                          [attr.aria-expanded]="isPolicyOpen(position, endpoint)"
                          (click)="togglePolicy(position)"
                        >
                          <app-icon
                            [name]="
                              isPolicyOpen(position, endpoint) ? 'chevron-down' : 'chevron-right'
                            "
                            [size]="14"
                          />
                          Own authentication, limits and quotas
                        </button>
                        @if (isPolicyOpen(position, endpoint)) {
                          <div class="border-line grid gap-3 border-t pt-2 sm:grid-cols-2">
                            <div class="sm:col-span-2">
                              <label class="mb-1 block text-xs font-medium">Authentication</label>
                              <select
                                class="field"
                                [attr.aria-label]="'Authentication of endpoint ' + (position + 1)"
                                [value]="endpoint.authMode"
                                (change)="
                                  setEndpointValue(
                                    field,
                                    position,
                                    'authMode',
                                    $any($event.target).value
                                  )
                                "
                              >
                                <option value="">Same as the route</option>
                                <option value="NONE">None (public)</option>
                                <option value="API_KEY">API key</option>
                                <option value="JWT">JWT</option>
                                <option value="API_KEY_OR_JWT">API key or JWT</option>
                              </select>
                            </div>
                            @for (limit of limitFields; track limit.key) {
                              <div>
                                <label class="mb-1 block text-xs font-medium">{{
                                  limit.label
                                }}</label>
                                <input
                                  class="field"
                                  type="number"
                                  min="1"
                                  placeholder="The route's"
                                  [attr.aria-label]="limit.label + ' of endpoint ' + (position + 1)"
                                  [value]="endpoint[limit.key]"
                                  (input)="
                                    setEndpointValue(
                                      field,
                                      position,
                                      limit.key,
                                      $any($event.target).value
                                    )
                                  "
                                />
                              </div>
                            }
                            <p class="text-muted text-xs sm:col-span-2">
                              What is empty uses the limit of the route and shares its counters;
                              what is set gets counters of its own. Each limit needs its rate and
                              its burst.
                            </p>
                          </div>
                        }
                      </div>
                    }
                    <button type="button" class="btn btn-outline" (click)="addEndpoint(field)">
                      <app-icon name="plus" />
                      Add endpoint
                    </button>
                  </div>
                }
                @case ('number') {
                  <input
                    class="field"
                    type="number"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.min]="field.min"
                    [attr.max]="field.max"
                    [attr.aria-invalid]="invalid(field)"
                  />
                }
                @case ('datetime') {
                  <input
                    class="field"
                    type="datetime-local"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.aria-invalid]="invalid(field)"
                  />
                }
                @case ('password') {
                  <input
                    class="field"
                    type="password"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.maxlength]="field.maxLength"
                    [attr.aria-invalid]="invalid(field)"
                    autocomplete="new-password"
                  />
                }
                @default {
                  <input
                    class="field"
                    type="text"
                    [id]="'field-' + field.key"
                    [formControlName]="field.key"
                    [attr.placeholder]="placeholderOf(field)"
                    [attr.maxlength]="field.maxLength"
                    [attr.aria-invalid]="invalid(field)"
                    autocomplete="off"
                  />
                }
              }
            }

            @if (invalid(field)) {
              <p class="text-danger mt-1 text-xs" role="alert">{{ errorOf(field) }}</p>
            } @else if (hintOf(field)) {
              <p class="text-muted mt-1 text-xs">{{ hintOf(field) }}</p>
            }
            @if (autoFillNotes()[field.key]; as note) {
              <p
                class="mt-1 text-xs"
                [class.text-primary]="!note.failed"
                [class.text-danger]="note.failed"
                role="status"
              >
                {{ note.text }}
              </p>
            }
          </div>
        }
      </form>

      <div footer class="flex gap-2">
        <button type="button" class="btn btn-ghost" (click)="cancelled.emit()">Cancel</button>
        <button type="submit" form="resource-form" class="btn btn-primary" [disabled]="saving()">
          {{ saving() ? 'Saving…' : row() ? 'Save changes' : 'Create' }}
        </button>
      </div>
    </app-modal>
  `,
})
export class ResourceForm<T extends object> implements OnInit {
  /** Resource being edited. */
  readonly config = input.required<ResourceConfig<T>>();

  /** Row to edit, or null to create a new one. */
  readonly row = input<T | null>(null);

  /** Names of the existing routes, for the route fields. */
  readonly routeNames = input<string[]>([]);

  /** Emitted with the API response once the row is saved. */
  readonly saved = output<unknown>();

  /** Emitted when the user closes the dialog without saving. */
  readonly cancelled = output<void>();

  protected form = new FormGroup<Record<string, FormControl>>({});
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly api = inject(AdminApi);
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private readonly value = signal<FormValue>({});

  /** What the form remembers of each field that fills itself from a URL. */
  private readonly autoFillStates = new Map<string, AutoFillState>();

  /** Text under the fields that fill themselves: that it was loaded, or why it was not. */
  protected readonly autoFillNotes = signal<Record<string, { text: string; failed: boolean }>>({});

  protected readonly title = computed(() =>
    this.row() ? `Edit ${this.config().singular}` : `New ${this.config().singular}`,
  );

  /** Fields shown for the current value of the form (conditional fields and create-only fields). */
  protected readonly visibleFields = computed(() =>
    this.config().fields.filter(
      (field) =>
        (!field.createOnly || !this.row()) &&
        (!field.editOnly || !!this.row()) &&
        (!field.visibleWhen || field.visibleWhen(this.value())),
    ),
  );

  constructor() {
    // Hidden fields are disabled so that their validators do not block the form
    effect(() => {
      const visible = new Set(this.visibleFields().map((field) => field.key));
      for (const [key, control] of Object.entries(this.form.controls)) {
        if (visible.has(key)) {
          control.enable({ emitEvent: false });
        } else {
          control.disable({ emitEvent: false });
        }
      }
    });
  }

  ngOnInit(): void {
    const config = this.config();
    const initial = this.row() ? config.toForm(this.row() as T) : {};
    for (const field of config.fields) {
      const start = this.row() ? initial[field.key] : field.defaultValue;
      this.form.addControl(
        field.key,
        new FormControl(start ?? this.emptyValue(field), this.validatorsOf(field)),
      );
    }
    this.value.set(this.form.getRawValue());
    this.syncAutoFill();
    this.form.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.value.set(this.form.getRawValue());
      this.syncAutoFill();
    });
  }

  /**
   * Fills (or empties) the fields that fill themselves from a URL, when their condition changes. It only
   * runs when creating: an existing row keeps what it has, and an empty key means "keep the stored one".
   */
  private syncAutoFill(): void {
    if (this.row()) {
      return;
    }
    for (const field of this.config().fields) {
      const autoFill = field.autoFill;
      const control: FormControl | undefined = this.form.controls[field.key];
      if (!autoFill || !control) {
        continue;
      }
      const state = this.autoFillStates.get(field.key) ?? { ...INITIAL_AUTO_FILL_STATE };
      const nowActive = autoFill.when(this.value());
      const action = autoFillAction(state, nowActive, String(control.value ?? ''));
      state.active = nowActive;
      this.autoFillStates.set(field.key, state);
      if (action === 'clear') {
        state.filled = null;
        control.setValue('');
        this.setAutoFillNote(field.key, null);
      } else if (action === 'load') {
        this.loadAutoFill(field, control, state);
      } else if (!nowActive) {
        this.setAutoFillNote(field.key, null);
      }
    }
  }

  private loadAutoFill(field: FieldDef, control: FormControl, state: AutoFillState): void {
    const autoFill = field.autoFill;
    if (!autoFill) {
      return;
    }
    this.http
      .get(autoFill.url, { responseType: 'text' })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (text) => {
          const loaded = text.trim();
          // The user may have written something, or changed the algorithm, while the text was on its way
          if (loaded && state.active && String(control.value ?? '').trim() === '') {
            state.filled = loaded;
            control.setValue(loaded);
            this.setAutoFillNote(field.key, { text: autoFill.loadedNote, failed: false });
          }
        },
        error: () => this.setAutoFillNote(field.key, { text: autoFill.failedNote, failed: true }),
      });
  }

  private setAutoFillNote(key: string, note: { text: string; failed: boolean } | null): void {
    this.autoFillNotes.update((notes) => {
      const next = { ...notes };
      if (note) {
        next[key] = note;
      } else {
        delete next[key];
      }
      return next;
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const config = this.config();
    const body = config.toRequest(this.form.getRawValue(), this.row());
    this.saving.set(true);
    this.error.set(null);
    const request$ = this.row()
      ? this.api.update<unknown>(config.path, config.idOf(this.row() as T), body, config.base)
      : this.api.create<unknown>(config.path, body, config.base);
    request$.subscribe({
      next: (result) => {
        this.saving.set(false);
        this.saved.emit(result);
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.error.set(errorMessage(err));
        for (const failure of fieldErrors(err)) {
          this.form.controls[failure.field]?.setErrors({ server: failure.message });
        }
      },
    });
  }

  protected invalid(field: FieldDef): boolean {
    const control: AbstractControl | undefined = this.form.controls[field.key];
    return !!control && control.invalid && (control.touched || control.dirty);
  }

  /** Example text of a field: the one that depends on the current form, else the fixed one. */
  protected placeholderOf(field: FieldDef): string | undefined {
    return field.placeholderWhen?.(this.value()) ?? field.placeholder;
  }

  /** Help text of a field: the one that depends on the current form, else the fixed one. */
  protected hintOf(field: FieldDef): string | undefined {
    return field.hintWhen?.(this.value()) ?? field.hint;
  }

  protected errorOf(field: FieldDef): string {
    const errors = this.form.controls[field.key]?.errors ?? {};
    if (errors['server']) {
      return String(errors['server']);
    }
    if (errors['endpoints']) {
      return String(errors['endpoints']);
    }
    if (errors['required']) {
      return `${field.label} is required.`;
    }
    if (errors['min']) {
      return `Must be at least ${field.min}.`;
    }
    if (errors['max']) {
      return `Must be at most ${field.max}.`;
    }
    if (errors['pattern']) {
      return field.patternMessage ?? 'The value is not valid.';
    }
    if (errors['maxlength']) {
      return `At most ${field.maxLength} characters.`;
    }
    return 'The value is not valid.';
  }

  /** Routes offered by a `routes` field: the existing ones plus any selected one that no longer exists. */
  protected routeOptions(field: FieldDef): string[] {
    if (field.options) {
      return field.options.map((option) => option.value);
    }
    const selected = this.selectedRoutes(field);
    return [...new Set([...this.routeNames(), ...selected])].sort();
  }

  protected endpointsOf(field: FieldDef): EndpointFormValue[] {
    const value = this.form.controls[field.key]?.value;
    return Array.isArray(value) ? (value as EndpointFormValue[]) : [];
  }

  /** Path the gateway will match for an endpoint, with the prefix that is typed in the form. */
  protected previewPath(path: string): string {
    return publicPath(this.value()['prefix'], path);
  }

  protected addEndpoint(field: FieldDef): void {
    this.setEndpoints(field, [...this.endpointsOf(field), blankEndpoint()]);
  }

  protected removeEndpoint(field: FieldDef, index: number): void {
    // The rows after the removed one move up: so do their open sections
    this.policyOpen.set(
      new Set(
        [...this.policyOpen()]
          .filter((open) => open !== index)
          .map((open) => (open > index ? open - 1 : open)),
      ),
    );
    this.setEndpoints(
      field,
      this.endpointsOf(field).filter((_, position) => position !== index),
    );
  }

  protected setEndpointPath(field: FieldDef, index: number, path: string): void {
    this.updateEndpoint(field, index, (endpoint) => ({ ...endpoint, path }));
  }

  protected readonly limitFields: { key: EndpointNumberField; label: string }[] = [
    { key: 'replenishRate', label: 'Requests per second per IP' },
    { key: 'burstCapacity', label: 'Burst per IP' },
    { key: 'identityReplenishRate', label: 'Requests per second per caller' },
    { key: 'identityBurstCapacity', label: 'Burst per caller' },
    { key: 'dailyQuota', label: 'Quota per day' },
    { key: 'monthlyQuota', label: 'Quota per month' },
  ];

  private readonly policyOpen = signal<ReadonlySet<number>>(new Set());

  /** An endpoint that already sets something for itself is always shown open. */
  protected isPolicyOpen(index: number, endpoint: EndpointFormValue): boolean {
    return this.policyOpen().has(index) || hasOwnPolicy(endpoint);
  }

  protected togglePolicy(index: number): void {
    const next = new Set(this.policyOpen());
    if (!next.delete(index)) {
      next.add(index);
    }
    this.policyOpen.set(next);
  }

  protected setEndpointValue(
    field: FieldDef,
    index: number,
    key: 'authMode' | EndpointNumberField,
    value: string,
  ): void {
    this.updateEndpoint(field, index, (endpoint) => ({ ...endpoint, [key]: value }));
  }

  protected setEndpointEnabled(field: FieldDef, index: number, enabled: boolean): void {
    this.updateEndpoint(field, index, (endpoint) => ({ ...endpoint, enabled }));
  }

  protected toggleEndpointMethod(
    field: FieldDef,
    index: number,
    method: string,
    checked: boolean,
  ): void {
    const order = (field.options ?? []).map((option) => option.value);
    this.updateEndpoint(field, index, (endpoint) => {
      const without = endpoint.methods.filter((item) => item !== method);
      const methods = checked ? [...without, method] : without;
      return { ...endpoint, methods: order.filter((item) => methods.includes(item)) };
    });
  }

  private updateEndpoint(
    field: FieldDef,
    index: number,
    change: (endpoint: EndpointFormValue) => EndpointFormValue,
  ): void {
    this.setEndpoints(
      field,
      this.endpointsOf(field).map((endpoint, position) =>
        position === index ? change(endpoint) : endpoint,
      ),
    );
  }

  private setEndpoints(field: FieldDef, endpoints: EndpointFormValue[]): void {
    const control = this.form.controls[field.key];
    control.setValue(endpoints);
    control.markAsDirty();
    control.markAsTouched();
  }

  protected isRouteSelected(field: FieldDef, name: string): boolean {
    return this.selectedRoutes(field).includes(name);
  }

  protected toggleRoute(field: FieldDef, name: string, checked: boolean): void {
    const control = this.form.controls[field.key];
    const current = this.selectedRoutes(field).filter((route) => route !== name);
    control.setValue(checked ? [...current, name] : current);
    control.markAsDirty();
    control.markAsTouched();
  }

  private selectedRoutes(field: FieldDef): string[] {
    const value = this.form.controls[field.key]?.value;
    return Array.isArray(value) ? (value as string[]) : [];
  }

  private emptyValue(field: FieldDef): string | boolean | string[] | EndpointFormValue[] | null {
    if (field.type === 'checkbox') {
      return false;
    }
    if (field.type === 'endpoints') {
      return [blankEndpoint()];
    }
    if (field.type === 'routes') {
      return [];
    }
    return field.type === 'number' ? null : '';
  }

  private validatorsOf(field: FieldDef): ValidatorFn[] {
    const validators: ValidatorFn[] = [];
    if (field.required) {
      validators.push(Validators.required);
    }
    if (field.min !== undefined) {
      validators.push(Validators.min(field.min));
    }
    if (field.max !== undefined) {
      validators.push(Validators.max(field.max));
    }
    if (field.maxLength !== undefined) {
      validators.push(Validators.maxLength(field.maxLength));
    }
    if (field.pattern !== undefined) {
      validators.push(Validators.pattern(field.pattern));
    }
    if (field.type === 'endpoints') {
      validators.push((control) => {
        const problem = validateEndpoints(control.value);
        return problem ? { endpoints: problem } : null;
      });
    }
    return validators;
  }
}
