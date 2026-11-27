import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from './constants';
import { Page } from './models';

/** Filters and paging of a list request. */
export interface ListOptions {
  page?: number;
  size?: number;
  routeName?: string;
}

/** Identifier of a row: numeric for most resources, the client id for the OAuth2 clients. */
export type RowId = string | number;

/**
 * Generic client of the REST resources of the administration API and of the security API. The
 * paths are relative to the base of the API (`API_BASE` by default).
 */
@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  list<T>(path: string, options: ListOptions = {}, base: string = API_BASE): Observable<Page<T>> {
    let params = new HttpParams();
    if (options.page !== undefined) {
      params = params.set('page', options.page);
    }
    if (options.size !== undefined) {
      params = params.set('size', options.size);
    }
    if (options.routeName) {
      params = params.set('routeName', options.routeName);
    }
    return this.http.get<Page<T>>(`${base}/${path}`, { params });
  }

  create<T>(path: string, body: unknown, base: string = API_BASE): Observable<T> {
    return this.http.post<T>(`${base}/${path}`, body);
  }

  update<T>(path: string, id: RowId, body: unknown, base: string = API_BASE): Observable<T> {
    return this.http.put<T>(`${base}/${path}/${encodeURIComponent(String(id))}`, body);
  }

  remove(path: string, id: RowId, base: string = API_BASE): Observable<void> {
    return this.http.delete<void>(`${base}/${path}/${encodeURIComponent(String(id))}`);
  }

  /** Calls an action of a row, e.g. `POST clients/billing/rotate-secret`. */
  action<T>(path: string, id: RowId, action: string, base: string = API_BASE): Observable<T> {
    return this.http.post<T>(`${base}/${path}/${encodeURIComponent(String(id))}/${action}`, null);
  }
}
