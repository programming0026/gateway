import { Injectable, signal } from '@angular/core';
import { TOAST_DURATION_MS } from './constants';

/** Kind of notification. */
export type ToastKind = 'success' | 'error';

/** A notification. */
export interface Toast {
  id: number;
  kind: ToastKind;
  message: string;
}

/** Short notifications shown in a corner of the screen. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;

  readonly toasts = signal<Toast[]>([]);

  success(message: string): void {
    this.show('success', message);
  }

  error(message: string): void {
    this.show('error', message);
  }

  dismiss(id: number): void {
    this.toasts.update((list) => list.filter((toast) => toast.id !== id));
  }

  private show(kind: ToastKind, message: string): void {
    const id = this.nextId++;
    this.toasts.update((list) => [...list, { id, kind, message }]);
    setTimeout(() => this.dismiss(id), TOAST_DURATION_MS);
  }
}
