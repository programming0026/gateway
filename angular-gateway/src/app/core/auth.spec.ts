import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { AuthService, encodeBasic } from './auth';
import { authInterceptor } from './auth-interceptor';
import { API_BASE, SECURITY_API_BASE, STORAGE_KEYS } from './constants';

describe('AuthService', () => {
  let http: HttpTestingController;
  let auth: AuthService;
  let navigate: ReturnType<typeof vi.spyOn>;

  const adminRequest = () => http.expectOne((r) => r.url === `${API_BASE}/users/me`);
  const securityRequest = () => http.expectOne((r) => r.url === `${SECURITY_API_BASE}/clients`);
  const ok = { content: [] };
  const adminUser = { username: 'admin', role: 'ADMIN' };
  const unauthorized = { status: 401, statusText: 'Unauthorized' };

  /** Signs in and answers both APIs; the security one accepts the credentials unless told otherwise. */
  function signIn(securityAccepts = true): void {
    auth.login('admin', 'secret').subscribe();
    adminRequest().flush(adminUser);
    if (securityAccepts) {
      securityRequest().flush(ok);
    } else {
      securityRequest().flush({ message: 'no' }, unauthorized);
    }
  }

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  it('encodes the Basic credentials as UTF-8 Base64', () => {
    expect(encodeBasic('admin', 'secret')).toBe(btoa('admin:secret'));
    expect(encodeBasic('añb', 'ñ')).toBe(
      btoa(String.fromCharCode(...new TextEncoder().encode('añb:ñ'))),
    );
  });

  it('starts a session when the administration API accepts the credentials', () => {
    let done = false;

    auth.login('admin', 'secret').subscribe(() => (done = true));
    const request = adminRequest();
    expect(request.request.headers.get('Authorization')).toBe(`Basic ${btoa('admin:secret')}`);
    request.flush(adminUser);
    securityRequest().flush(ok);

    expect(done).toBe(true);
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.username()).toBe('admin');
    expect(sessionStorage.getItem(STORAGE_KEYS.auth)).toBe(btoa('admin:secret'));
    expect(auth.role()).toBe('ADMIN');
    expect(auth.isAdmin()).toBe(true);
    expect(sessionStorage.getItem(STORAGE_KEYS.role)).toBe('ADMIN');
  });

  it('knows a user that is not an administrator, and forgets the role on sign out', () => {
    auth.login('maria', 'secret').subscribe();
    adminRequest().flush({ username: 'maria', role: 'USER' });
    securityRequest().flush(ok);

    expect(auth.isAdmin()).toBe(false);
    expect(auth.role()).toBe('USER');

    auth.logout();

    expect(auth.role()).toBeNull();
    expect(sessionStorage.getItem(STORAGE_KEYS.role)).toBeNull();
  });

  it('changes a password without a session, sending only what the API needs', () => {
    let done = false;

    auth.changePassword('maria', 'old-password', 'new-password').subscribe(() => (done = true));
    const request = http.expectOne(`${API_BASE}/users/change-password`);
    request.flush(null, { status: 204, statusText: 'No Content' });

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      username: 'maria',
      currentPassword: 'old-password',
      newPassword: 'new-password',
    });
    expect(request.request.headers.has('Authorization')).toBe(false);
    expect(done).toBe(true);
    // A wrong current password (401) must not behave like an expired session
    expect(auth.isAuthenticated()).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('does not take an unknown role from the storage', () => {
    sessionStorage.setItem(STORAGE_KEYS.role, 'ROOT');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });

    const restored = TestBed.inject(AuthService);

    expect(restored.role()).toBeNull();
    expect(restored.isAdmin()).toBe(false);
  });

  it('does not start a session when the credentials are rejected', () => {
    let failed = false;

    auth.login('admin', 'wrong').subscribe({ error: () => (failed = true) });
    adminRequest().flush({ message: 'no' }, unauthorized);

    expect(failed).toBe(true);
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.securityConnected()).toBe(false);
    // A failed login must not trigger the "session expired" logout of the interceptor
    expect(navigate).not.toHaveBeenCalled();
  });

  it('also connects to the security API when the same credentials are valid there', () => {
    signIn(true);

    expect(auth.securityConnected()).toBe(true);
    expect(sessionStorage.getItem(STORAGE_KEYS.securityAuth)).toBe(btoa('admin:secret'));
  });

  it('stays disconnected from the security API when it rejects the credentials, without signing out', () => {
    signIn(false);

    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.securityConnected()).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('connects to the security API with its own credentials', () => {
    signIn(false);

    auth.connectSecurity('sec-admin', 'other').subscribe();
    const request = securityRequest();
    expect(request.request.headers.get('Authorization')).toBe(`Basic ${btoa('sec-admin:other')}`);
    request.flush(ok);

    expect(auth.securityConnected()).toBe(true);
    expect(auth.authorizationHeader('security')).toBe(`Basic ${btoa('sec-admin:other')}`);
    // The administration API keeps its own credentials
    expect(auth.authorizationHeader('admin')).toBe(`Basic ${btoa('admin:secret')}`);
  });

  it('sends each API its own credentials and nothing to other hosts', () => {
    signIn(false);
    auth.connectSecurity('sec-admin', 'other').subscribe();
    securityRequest().flush(ok);
    const client = TestBed.inject(HttpClient);

    client.get(`${API_BASE}/api-keys`).subscribe();
    client.get(`${SECURITY_API_BASE}/clients/billing`).subscribe();
    client.get('https://example.com/other').subscribe();

    expect(http.expectOne(`${API_BASE}/api-keys`).request.headers.get('Authorization')).toBe(
      `Basic ${btoa('admin:secret')}`,
    );
    expect(
      http.expectOne(`${SECURITY_API_BASE}/clients/billing`).request.headers.get('Authorization'),
    ).toBe(`Basic ${btoa('sec-admin:other')}`);
    expect(http.expectOne('https://example.com/other').request.headers.has('Authorization')).toBe(
      false,
    );
  });

  it('ends the session and goes to the login page when the administration API answers 401', () => {
    signIn();

    TestBed.inject(HttpClient)
      .get(`${API_BASE}/routes`)
      .subscribe({ error: () => undefined });
    http.expectOne(`${API_BASE}/routes`).flush({}, unauthorized);

    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.securityConnected()).toBe(false);
    expect(sessionStorage.getItem(STORAGE_KEYS.auth)).toBeNull();
    expect(sessionStorage.getItem(STORAGE_KEYS.securityAuth)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('only forgets the security credentials when the security API answers 401', () => {
    signIn();

    TestBed.inject(HttpClient)
      .get(`${SECURITY_API_BASE}/clients`)
      .subscribe({ error: () => undefined });
    http.expectOne(`${SECURITY_API_BASE}/clients`).flush({}, unauthorized);

    expect(auth.securityConnected()).toBe(false);
    // The administration session is not affected: only the pages of the security API ask again
    expect(auth.isAuthenticated()).toBe(true);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('restores both sessions from the storage', () => {
    sessionStorage.setItem(STORAGE_KEYS.auth, 'dG9rZW4=');
    sessionStorage.setItem(STORAGE_KEYS.user, 'admin');
    sessionStorage.setItem(STORAGE_KEYS.securityAuth, 'c2VjdXJpdHk=');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });

    const restored = TestBed.inject(AuthService);

    expect(restored.isAuthenticated()).toBe(true);
    expect(restored.authorizationHeader()).toBe('Basic dG9rZW4=');
    expect(restored.securityConnected()).toBe(true);
    expect(restored.authorizationHeader('security')).toBe('Basic c2VjdXJpdHk=');
  });

  it('asks for the public key of the security server without credentials, and a failure does not disconnect', () => {
    signIn();
    expect(auth.securityConnected()).toBe(true);

    TestBed.inject(HttpClient)
      .get(`${SECURITY_API_BASE}/public-key.pem`, { responseType: 'text' })
      .subscribe({ error: () => undefined });
    const request = http.expectOne(`${SECURITY_API_BASE}/public-key.pem`);
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush('nope', { status: 401, statusText: 'Unauthorized' });

    // It is public: even if it failed, the stored credentials are not touched
    expect(auth.securityConnected()).toBe(true);
    expect(auth.isAuthenticated()).toBe(true);
  });
});
