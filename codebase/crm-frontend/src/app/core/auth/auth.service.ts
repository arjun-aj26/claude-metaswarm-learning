import { Injectable, signal, computed } from '@angular/core';
import { HttpClient }                   from '@angular/common/http';
import { Router }                       from '@angular/router';
import { tap }                          from 'rxjs/operators';
import { Observable }                   from 'rxjs';
import { environment }                  from '../../../environments/environment';

export interface AuthTokens {
  accessToken:  string;
  refreshToken: string;
  expiresIn:    number;
  tokenType:    string;
}

export interface LoginRequest {
  email:    string;
  password: string;
  tenantSlug: string;
}

export interface CrmUser {
  userId:      string;
  tenantId:    string;
  tenantSlug:  string;
  email:       string;
  roles:       string[];
  permissions: string[];
  planTier:    string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly TOKEN_KEY   = 'crm_access_token';
  private readonly REFRESH_KEY = 'crm_refresh_token';
  private readonly USER_KEY    = 'crm_user';

  private _user   = signal<CrmUser | null>(this.loadUser());
  private _token  = signal<string | null>(this.loadToken());

  readonly user       = this._user.asReadonly();
  readonly token      = this._token.asReadonly();
  readonly isLoggedIn = computed(() => !!this._token());
  readonly tenantSlug = computed(() => this._user()?.tenantSlug ?? '');

  constructor(private http: HttpClient, private router: Router) {}

  login(req: LoginRequest): Observable<AuthTokens> {
    return this.http.post<AuthTokens>(`${environment.apiBase}/auth/login`, req).pipe(
      tap(tokens => this.storeTokens(tokens))
    );
  }

  refreshToken(): Observable<AuthTokens> {
    const refresh = localStorage.getItem(this.REFRESH_KEY) ?? '';
    return this.http.post<AuthTokens>(`${environment.apiBase}/auth/refresh`, { refreshToken: refresh }).pipe(
      tap(tokens => this.storeTokens(tokens))
    );
  }

  logout(): void {
    const token = this._token();
    if (token) {
      this.http.post(`${environment.apiBase}/auth/logout`, {}).subscribe({ error: () => {} });
    }
    this.clearSession();
    this.router.navigate(['/login']);
  }

  hasPermission(permission: string): boolean {
    return this._user()?.permissions.includes(permission) ?? false;
  }

  hasRole(role: string): boolean {
    return this._user()?.roles.includes(role) ?? false;
  }

  private storeTokens(tokens: AuthTokens): void {
    localStorage.setItem(this.TOKEN_KEY, tokens.accessToken);
    localStorage.setItem(this.REFRESH_KEY, tokens.refreshToken);
    const user = this.parseJwt(tokens.accessToken);
    localStorage.setItem(this.USER_KEY, JSON.stringify(user));
    this._token.set(tokens.accessToken);
    this._user.set(user);
  }

  private clearSession(): void {
    localStorage.removeItem(this.TOKEN_KEY);
    localStorage.removeItem(this.REFRESH_KEY);
    localStorage.removeItem(this.USER_KEY);
    this._token.set(null);
    this._user.set(null);
  }

  private loadToken(): string | null {
    return localStorage.getItem(this.TOKEN_KEY);
  }

  private loadUser(): CrmUser | null {
    const raw = localStorage.getItem(this.USER_KEY);
    try { return raw ? JSON.parse(raw) : null; } catch { return null; }
  }

  private parseJwt(token: string): CrmUser {
    const payload = JSON.parse(atob(token.split('.')[1]));
    return {
      userId:      payload.sub,
      tenantId:    payload.tenant_id,
      tenantSlug:  payload.tenant_slug,
      email:       payload.email,
      roles:       payload.roles ?? [],
      permissions: payload.permissions ?? [],
      planTier:    payload.plan_tier ?? 'STANDARD',
    };
  }
}
