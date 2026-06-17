import { Component, inject, signal } from '@angular/core';
import { Router }                    from '@angular/router';
import { FormsModule }               from '@angular/forms';
import { AuthService }               from '../../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="login-page">
      <div class="login-card crm-card">
        <div class="login-logo">
          <i class="ti ti-chart-bar"></i>
          <h1>Enterprise CRM</h1>
        </div>

        <form (ngSubmit)="submit()" #f="ngForm">
          @if (error()) {
            <div class="login-error">{{ error() }}</div>
          }

          <div class="field">
            <label for="email">Email</label>
            <input id="email" type="email" name="email"
                   [(ngModel)]="email" required autocomplete="email"
                   placeholder="you@company.com" />
          </div>

          <div class="field">
            <label for="tenantSlug">Tenant</label>
            <input id="tenantSlug" type="text" name="tenantSlug"
                   [(ngModel)]="tenantSlug" required
                   placeholder="your-company" />
          </div>

          <div class="field">
            <label for="password">Password</label>
            <input id="password" type="password" name="password"
                   [(ngModel)]="password" required autocomplete="current-password"
                   placeholder="••••••••" />
          </div>

          <button class="btn btn--primary login-btn" type="submit" [disabled]="loading()">
            @if (loading()) {
              <i class="ti ti-loader-2 spin"></i> Signing in…
            } @else {
              Sign in
            }
          </button>
        </form>
      </div>
    </div>
  `,
  styles: [`
    .login-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: var(--crm-bg);
    }
    .login-card {
      width: 380px;
      padding: 40px;
    }
    .login-logo {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 32px;
      color: var(--crm-navy);
    }
    .login-logo i { font-size: 28px; }
    .login-logo h1 { font-size: 20px; font-weight: 600; margin: 0; }
    .field { display: flex; flex-direction: column; gap: 6px; margin-bottom: 16px; }
    .field label { font-size: 13px; font-weight: 500; color: #57606a; }
    .field input {
      border: 1px solid var(--crm-border);
      border-radius: 6px;
      padding: 9px 12px;
      font-size: 14px;
      outline: none;
      transition: border-color 0.15s;
    }
    .field input:focus { border-color: var(--crm-blue); }
    .login-btn { width: 100%; margin-top: 8px; }
    .login-error {
      background: #fef2f2;
      border: 1px solid #fecaca;
      color: #b91c1c;
      border-radius: 6px;
      padding: 10px 14px;
      font-size: 13px;
      margin-bottom: 16px;
    }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class LoginComponent {
  private auth   = inject(AuthService);
  private router = inject(Router);

  email    = '';
  password = '';
  loading  = signal(false);
  error    = signal('');

  tenantSlug = '';

  submit(): void {
    if (!this.email || !this.password || !this.tenantSlug) return;
    this.loading.set(true);
    this.error.set('');

    this.auth.login({ email: this.email, password: this.password, tenantSlug: this.tenantSlug }).subscribe({
      next: () => this.router.navigate(['/']),
      error: (err: { error?: { message?: string } }) => {
        this.loading.set(false);
        this.error.set(err?.error?.message ?? 'Invalid credentials. Please try again.');
      },
    });
  }
}
