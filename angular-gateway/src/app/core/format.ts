import { HttpErrorResponse } from '@angular/common/http';
import { ErrorResponse, FieldError } from './models';

/** Placeholder shown when a value is empty. */
export const EMPTY = '—';

const pad = (value: number): string => String(value).padStart(2, '0');

/** Formats an ISO date as "MM-DD-YYYY HH:mm" in the local time zone. */
export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) {
    return EMPTY;
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return EMPTY;
  }
  return (
    `${pad(date.getMonth() + 1)}-${pad(date.getDate())}-${date.getFullYear()} ` +
    `${pad(date.getHours())}:${pad(date.getMinutes())}`
  );
}

/** Converts an ISO instant into the value of a `datetime-local` input (local time). */
export function toLocalInput(iso: string | null | undefined): string {
  if (!iso) {
    return '';
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}` +
    `T${pad(date.getHours())}:${pad(date.getMinutes())}`
  );
}

/** Converts the value of a `datetime-local` input (local time) into an ISO instant (UTC), or null if empty. */
export function toIsoInstant(localValue: string | null | undefined): string | null {
  if (!localValue) {
    return null;
  }
  const date = new Date(localValue);
  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}

/** Returns the error body of the API, if the error has one. */
export function errorBody(error: unknown): ErrorResponse | null {
  if (error instanceof HttpErrorResponse && error.error && typeof error.error === 'object') {
    const body = error.error as Partial<ErrorResponse>;
    if (typeof body.message === 'string') {
      return body as ErrorResponse;
    }
  }
  return null;
}

/** Message to show to the user for a failed request. */
export function errorMessage(error: unknown): string {
  const body = errorBody(error);
  if (body) {
    return body.message;
  }
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'The server cannot be reached. Check that the administration API is running.';
    }
    if (error.status === 401) {
      return 'Your session is not valid. Sign in again.';
    }
    return `The request failed (HTTP ${error.status}).`;
  }
  return 'Unexpected error.';
}

/** Field errors of a failed request (empty if there are none). */
export function fieldErrors(error: unknown): FieldError[] {
  return errorBody(error)?.errors ?? [];
}
