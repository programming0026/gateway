import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';
import { API_BASE, SECURITY_API_BASE, STORAGE_KEYS } from './constants';
import { CurrentUser, UserRole } from './models';

/** The REST APIs the console talks to, each one with its own administrator. */
export type ApiName = 'admin' | 'security';

/** Encodes "user:password" as Base64 (UTF-8 safe) for the HTTP Basic header. */
export function encodeBasic(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  let binary = '';
  bytes.forEach((byte) => (binary += String.fromCharCode(byte)));
  return btoa(binary);
}

function readStorage(key: string): string | null {
  try {
    return sessionStorage.getItem(key);
  } catch {
    return null;
  }
}

function writeStorage(key: string, value: string | null): void {
  try {
    if (value === null) {
      sessionStorage.removeItem(key);
    } else {
      sessionStorage.setItem(key, value);
    }
  } catch {
    // The storage is not available (private mode, ...): the session just lasts until a reload.
  }
}

/** The role in a stored or received text, or null when it is not a known role. */
function roleOf(value: string | null | undefined): UserRole | null {
  return value === 'ADMIN' || value === 'USER' ? value : null;
}

/**
 * Session of a user of the console. Both APIs use HTTP Basic, so the credentials are kept in the
 * sessionStorage (cleared when the tab is closed) and sent in every request to that API.
 *
 * The console signs in to the administration API, which also tells the role of the user (ADMIN also
 * manages the users). The security API (OAuth2 clients) authenticates the same users: after signing
 * in, the same credentials are tried against it, and if they are not valid there the pages that need
 * it ask for other credentials.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly credentials = signal<string | null>(readStorage(STORAGE_KEYS.auth));
  private readonly securityCredentials = signal<string | null>(
    readStorage(STORAGE_KEYS.securityAuth),
  );

  /** Name of the signed in administrator. */
  readonly username = signal<string | null>(readStorage(STORAGE_KEYS.user));

  /** Role of the signed in user. */
  readonly role = signal<UserRole | null>(roleOf(readStorage(STORAGE_KEYS.role)));

  /** Whether the signed in user is an administrator (can manage the users). */
  readonly isAdmin = computed(() => this.role() === 'ADMIN');

  /** Whether there is a session. */
  readonly isAuthenticated = computed(() => this.credentials() !== null);

  /** Whether the console is connected to the security API. */
  readonly securityConnected = computed(() => this.securityCredentials() !== null);

  /** Checks the credentials against the administration API and, if valid, starts the session. */
  login(username: string, password: string): Observable<void> {
    const token = encodeBasic(username, password);
    return this.http
      .get<CurrentUser>(`${API_BASE}/users/me`, {
        headers: { Authorization: `Basic ${token}` },
      })
      .pipe(
        tap((current) => {
          const role = roleOf(current?.role);
          this.credentials.set(token);
          this.username.set(current?.username ?? username);
          this.role.set(role);
          writeStorage(STORAGE_KEYS.auth, token);
          writeStorage(STORAGE_KEYS.user, current?.username ?? username);
          writeStorage(STORAGE_KEYS.role, role);
          // Usually both administrators are the same person: connect silently if the credentials also work there
          this.connectSecurity(username, password).subscribe({ error: () => undefined });
        }),
        map(() => undefined),
      );
  }

  /**
   * Changes a password. The user does not need to be signed in: the API checks the current password.
   * A wrong user or current password answers 401 (the same for both).
   */
  changePassword(username: string, currentPassword: string, newPassword: string): Observable<void> {
    return this.http
      .post(`${API_BASE}/users/change-password`, { username, currentPassword, newPassword })
      .pipe(map(() => undefined));
  }

  /** Checks the credentials against the security API and, if valid, connects to it. */
  connectSecurity(username: string, password: string): Observable<void> {
    const token = encodeBasic(username, password);
    return this.http
      .get(`${SECURITY_API_BASE}/clients`, {
        params: { size: 1 },
        headers: { Authorization: `Basic ${token}` },
      })
      .pipe(
        tap(() => {
          this.securityCredentials.set(token);
          writeStorage(STORAGE_KEYS.securityAuth, token);
        }),
        map(() => undefined),
      );
  }

  /** Forgets the credentials of the security API (the pages that need it ask for them again). */
  disconnectSecurity(): void {
    this.securityCredentials.set(null);
    writeStorage(STORAGE_KEYS.securityAuth, null);
  }

  /** Ends the session and goes to the login page. */
  logout(): void {
    this.credentials.set(null);
    this.username.set(null);
    this.role.set(null);
    writeStorage(STORAGE_KEYS.auth, null);
    writeStorage(STORAGE_KEYS.user, null);
    writeStorage(STORAGE_KEYS.role, null);
    this.disconnectSecurity();
    void this.router.navigate(['/login']);
  }

  /** Value of the Authorization header for an API, or null without credentials for it. */
  authorizationHeader(api: ApiName = 'admin'): string | null {
    const token = api === 'admin' ? this.credentials() : this.securityCredentials();
    return token ? `Basic ${token}` : null;
  }
}
