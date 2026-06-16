import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService }        from '../../core/auth/auth.service';

@Component({
  selector: 'app-topbar',
  standalone: true,
  imports: [RouterLink],
  template: `
    <header class="crm-topbar">
      <a class="crm-logo" routerLink="/">
        <i class="ti ti-chart-bar"></i>
        <span>Enterprise CRM</span>
      </a>

      <div class="crm-topbar-search">
        <i class="ti ti-search"></i>
        <input class="search-input" type="search" placeholder="Search leads, accounts, contacts…" />
      </div>

      <div class="crm-topbar-actions">
        <button class="btn btn--ghost btn--icon" title="Notifications">
          <i class="ti ti-bell"></i>
        </button>
        <div class="crm-user-menu" (click)="logout()">
          <div class="avatar avatar--sm">{{ initials() }}</div>
          <span>{{ auth.user()?.email }}</span>
          <i class="ti ti-logout"></i>
        </div>
      </div>
    </header>
  `,
  styles: [`
    .crm-topbar {
      grid-area: topbar;
      background: var(--crm-navy);
      color: #fff;
      display: flex;
      align-items: center;
      gap: 16px;
      padding: 0 20px;
      height: var(--crm-topbar-h);
    }
    .crm-logo {
      display: flex;
      align-items: center;
      gap: 8px;
      color: #fff;
      text-decoration: none;
      font-weight: 600;
      font-size: 15px;
      white-space: nowrap;
    }
    .crm-topbar-search {
      flex: 1;
      display: flex;
      align-items: center;
      gap: 8px;
      background: rgba(255,255,255,0.1);
      border-radius: 6px;
      padding: 0 12px;
      max-width: 480px;
    }
    .crm-topbar-search input {
      background: transparent;
      border: none;
      color: #fff;
      flex: 1;
      height: 34px;
      outline: none;
      font-size: 14px;
    }
    .crm-topbar-search input::placeholder { color: rgba(255,255,255,0.6); }
    .crm-topbar-actions {
      margin-left: auto;
      display: flex;
      align-items: center;
      gap: 12px;
    }
    .crm-user-menu {
      display: flex;
      align-items: center;
      gap: 8px;
      cursor: pointer;
      font-size: 13px;
      opacity: 0.9;
    }
    .crm-user-menu:hover { opacity: 1; }
    .btn--icon { padding: 6px; color: rgba(255,255,255,0.8); }
  `],
})
export class TopbarComponent {
  auth   = inject(AuthService);
  router = inject(Router);

  initials(): string {
    const email = this.auth.user()?.email ?? '';
    return email.slice(0, 2).toUpperCase();
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
