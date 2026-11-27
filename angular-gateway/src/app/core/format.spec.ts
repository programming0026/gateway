import { HttpErrorResponse } from '@angular/common/http';
import {
  EMPTY,
  errorMessage,
  fieldErrors,
  formatDateTime,
  toIsoInstant,
  toLocalInput,
} from './format';

describe('format helpers', () => {
  it('formats a date as MM-DD-YYYY HH:mm in local time', () => {
    const iso = new Date(2026, 10, 22, 21, 5).toISOString();

    expect(formatDateTime(iso)).toBe('11-22-2026 21:05');
  });

  it('shows a placeholder for empty or invalid dates', () => {
    expect(formatDateTime(null)).toBe(EMPTY);
    expect(formatDateTime(undefined)).toBe(EMPTY);
    expect(formatDateTime('not a date')).toBe(EMPTY);
  });

  it('converts between ISO instants and datetime-local values without losing the time', () => {
    const iso = new Date(2027, 0, 15, 8, 30).toISOString();

    const input = toLocalInput(iso);

    expect(input).toBe('2027-01-15T08:30');
    expect(toIsoInstant(input)).toBe(iso);
  });

  it('returns empty values for empty inputs', () => {
    expect(toLocalInput(null)).toBe('');
    expect(toIsoInstant('')).toBeNull();
    expect(toIsoInstant(null)).toBeNull();
    expect(toIsoInstant('garbage')).toBeNull();
  });

  it('uses the message of the API error body', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { status: 409, message: 'A route named x already exists' },
    });

    expect(errorMessage(error)).toBe('A route named x already exists');
  });

  it('describes connection and generic failures', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('cannot be reached');
    expect(errorMessage(new HttpErrorResponse({ status: 500, error: 'boom' }))).toContain(
      'HTTP 500',
    );
    expect(errorMessage(new Error('x'))).toBe('Unexpected error.');
  });

  it('extracts the field errors of a validation failure', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        status: 400,
        message: 'The request is not valid',
        errors: [{ field: 'cidr', message: 'invalid' }],
      },
    });

    expect(fieldErrors(error)).toEqual([{ field: 'cidr', message: 'invalid' }]);
    expect(fieldErrors(new Error('x'))).toEqual([]);
  });
});
