import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { LoginResponse, RegisterRequest, Role } from '../api/models';
import { SILENT } from '../api/http-context';

export interface CurrentUser {
  email: string;
  role: Role;
  /** Epoch milliseconds. */
  expiresAt: number;
}

const STORAGE_KEY = 'gulfshore.token';

/** Reads the claims the backend puts in the JWT: sub (email), roles, exp. */
export function decodeToken(token: string): CurrentUser | null {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    const role = payload.roles?.[0] as Role | undefined;
    if (!payload.sub || !role || !payload.exp) {
      return null;
    }
    return { email: payload.sub, role, expiresAt: payload.exp * 1000 };
  } catch {
    return null;
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  // sessionStorage: the login lasts for this browser tab and ends when it is closed
  private readonly token = signal<string | null>(sessionStorage.getItem(STORAGE_KEY));

  readonly user = computed(() => {
    const token = this.token();
    return token ? decodeToken(token) : null;
  });

  accessToken(): string | null {
    return this.token();
  }

  /** Logged in with a token that hasn't expired yet. */
  isAuthenticated(): boolean {
    const user = this.user();
    return user !== null && user.expiresAt > Date.now();
  }

  hasAnyRole(roles: readonly Role[]): boolean {
    const user = this.user();
    return user !== null && roles.includes(user.role);
  }

  login(email: string, password: string): Observable<CurrentUser> {
    return this.http
      .post<LoginResponse>('/api/v1/auth/login', { email, password }, { context: new HttpContext().set(SILENT, true) })
      .pipe(
        tap((res) => this.store(res.accessToken)),
        map(() => this.user()!),
      );
  }

  /** Guest sign-up on the booking site; signed in straight away. Errors (e.g. 409) are shown by the page. */
  register(request: RegisterRequest): Observable<CurrentUser> {
    return this.http
      .post<LoginResponse>('/api/v1/auth/register', request, { context: new HttpContext().set(SILENT, true) })
      .pipe(
        tap((res) => this.store(res.accessToken)),
        map(() => this.user()!),
      );
  }

  logout(): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.token.set(null);
  }

  private store(token: string): void {
    sessionStorage.setItem(STORAGE_KEY, token);
    this.token.set(token);
  }
}
