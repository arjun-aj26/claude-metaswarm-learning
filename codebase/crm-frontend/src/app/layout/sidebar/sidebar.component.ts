import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

interface NavItem {
  label: string;
  icon:  string;
  route: string;
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="crm-sidebar">
      <div class="nav-section">
        @for (item of navItems; track item.route) {
          <a class="nav-item"
             [routerLink]="item.route"
             routerLinkActive="nav-item--active">
            <i class="ti {{ item.icon }}"></i>
            <span>{{ item.label }}</span>
          </a>
        }
      </div>
    </nav>
  `,
  styles: [`
    .crm-sidebar {
      grid-area: sidebar;
      background: var(--crm-surface);
      border-right: 1px solid var(--crm-border);
      padding: 12px 0;
      overflow-y: auto;
    }
    .nav-section { display: flex; flex-direction: column; gap: 2px; padding: 0 8px; }
    .nav-item {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 9px 12px;
      border-radius: 6px;
      color: #57606a;
      text-decoration: none;
      font-size: 14px;
      transition: background 0.1s;
    }
    .nav-item:hover           { background: var(--crm-bg); color: #24292f; }
    .nav-item--active         { background: #dbeafe; color: var(--crm-blue); font-weight: 500; }
    .nav-item i               { font-size: 18px; }
  `],
})
export class SidebarComponent {
  navItems: NavItem[] = [
    { label: 'Dashboard',     icon: 'ti-layout-dashboard', route: '/dashboard'     },
    { label: 'Leads',         icon: 'ti-users',            route: '/leads'         },
    { label: 'Accounts',      icon: 'ti-building',         route: '/accounts'      },
    { label: 'Contacts',      icon: 'ti-user-circle',      route: '/contacts'      },
    { label: 'Opportunities', icon: 'ti-chart-bar',        route: '/opportunities' },
    { label: 'Activities',    icon: 'ti-calendar',         route: '/activities'    },
  ];
}
