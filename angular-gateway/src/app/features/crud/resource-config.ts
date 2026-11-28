import { RowId } from '../../core/admin-api';
import { IconName } from '../../shared/icon';

/** Kind of input of a form field. */
export type FieldType =
  | 'text'
  | 'number'
  | 'select'
  | 'checkbox'
  | 'textarea'
  | 'datetime'
  | 'route'
  | 'routes'
  | 'endpoints'
  | 'password';

/** Value of a form: field key -> value. */
export type FormValue = Record<string, unknown>;

/** Option of a select field. */
export interface SelectOption {
  value: string;
  label: string;
}

/** One line shown under a row when it is expanded (the children of a row of the tree). */
export interface DetailLine {
  /** Short text before the line, e.g. the methods of an endpoint. */
  label: string;
  /** Main text of the line. */
  text: string;
  /** `off` is shown dimmed, e.g. a disabled endpoint. */
  tone: 'ok' | 'off';
  /** What the line decides for itself (limits, authentication), empty when nothing. */
  extra?: string;
}

/** A field that fills itself with the text a public URL answers (e.g. the public key of the security server). */
export interface AutoFillDef {
  /** Where the text comes from: a GET that answers plain text. */
  url: string;
  /** The field is filled when this becomes true, only when creating and only if the field is empty. */
  when: (value: FormValue) => boolean;
  /** Text shown under the field once it was filled. */
  loadedNote: string;
  /** Text shown under the field when the text could not be loaded. */
  failedNote: string;
}

/** One field of the create/edit form of a resource. */
export interface FieldDef {
  key: string;
  label: string;
  type: FieldType;
  required?: boolean;
  placeholder?: string;
  hint?: string;
  /** Options of a `select` field. */
  options?: SelectOption[];
  /** Example text of the empty field that depends on the rest of the form (it wins over `placeholder`). */
  placeholderWhen?: (value: FormValue) => string | undefined;
  /** Help text that depends on the rest of the form (it wins over `hint`). */
  hintWhen?: (value: FormValue) => string | undefined;
  /** The field fills itself from a URL (create only). */
  autoFill?: AutoFillDef;
  /** The field is only shown (and validated) while this returns true. */
  visibleWhen?: (value: FormValue) => boolean;
  /** The field is only shown when creating. */
  createOnly?: boolean;
  /** The field is only shown when editing an existing row. */
  editOnly?: boolean;
  /** Initial value when creating. */
  defaultValue?: string | number | boolean;
  min?: number;
  max?: number;
  maxLength?: number;
  /** Regular expression the whole value must match, and the message when it does not. */
  pattern?: string;
  patternMessage?: string;
  /** For `route` fields: offer an "all routes" option (empty value). */
  allowEmpty?: boolean;
}

/** Column of the table of a resource. */
export interface ColumnDef<T> {
  header: string;
  value: (row: T) => string;
  /** How the cell is drawn. */
  kind?: 'text' | 'mono' | 'status';
  /** Colour of the dot of a `status` cell. */
  tone?: (row: T) => 'ok' | 'warn' | 'off';
}

/** Secret that is shown a single time after creating a resource. */
export interface CreatedSecret {
  title: string;
  label: string;
  value: string;
  note: string;
}

/**
 * An extra action of a row, besides edit and delete. The page knows how to run each `id`:
 * `rotate-secret` (confirms, calls the API and shows the new secret once) and `client-keys`
 * (opens the API keys of an OAuth2 client).
 */
export interface RowActionDef {
  id: 'rotate-secret' | 'client-keys';
  label: string;
  icon: IconName;
}

/** The identifier of a row: its `id` field. */
export const byId = (row: { id: number }): RowId => row.id;

/** Everything the generic CRUD page needs to manage one resource. */
export interface ResourceConfig<T extends object = object> {
  /** Key used in the routes (`data: { resource }`). */
  key: string;
  /** Path of the resource in its API. */
  path: string;
  /** Base path of the API; the administration API when omitted. */
  base?: string;
  /** Title of the page. */
  title: string;
  /** Singular name, e.g. "route". */
  singular: string;
  description: string;
  icon: IconName;
  columns: ColumnDef<T>[];
  fields: FieldDef[];
  /** Identifier of a row in the URLs of the API. */
  idOf: (row: T) => RowId;
  /** Form value of an existing row (to edit it). */
  toForm: (row: T) => FormValue;
  /** Body of the create/update request; `row` is null when creating. */
  toRequest: (value: FormValue, row: T | null) => unknown;
  /** Short text that identifies a row (used to confirm a deletion). */
  rowLabel: (row: T) => string;
  /** Secret returned by the creation, if any. */
  createdSecret?: (created: unknown) => CreatedSecret | null;
  /** Lines shown when a row is expanded; the rows of a resource that has them form a tree. */
  details?: (row: T) => DetailLine[];
  /** Offers to create the rows by importing an OpenAPI document (the routes). */
  importOpenApi?: boolean;
  /** Only the administrators see this resource (navigation and route). */
  adminOnly?: boolean;
  /** The rows can only be read: no create, edit or delete. */
  readOnly?: boolean;
  /** Extra actions of each row. */
  rowActions?: RowActionDef[];
  /** Secret returned by the `rotate-secret` action. */
  rotatedSecret?: (result: unknown) => CreatedSecret | null;
}
