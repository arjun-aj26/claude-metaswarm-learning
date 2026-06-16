import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TopbarComponent } from '../topbar/topbar.component';
import { SidebarComponent } from '../sidebar/sidebar.component';

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, TopbarComponent, SidebarComponent],
  template: `
    <div class="crm-shell">
      <app-topbar />
      <app-sidebar />
      <main class="crm-main"><router-outlet /></main>
    </div>
  `,
  styles: [`
    .crm-main {
      grid-area: main;
      overflow-y: auto;
      padding: 24px;
      background: var(--crm-bg);
    }
  `],
})
export class ShellComponent {}
