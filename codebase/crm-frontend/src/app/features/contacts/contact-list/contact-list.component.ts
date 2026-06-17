import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-contact-list',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="page-header">
      <h2 class="page-title">Contacts</h2>
    </div>

    <div class="crm-card">
      <div class="empty-state">
        <i class="ti ti-user-circle"></i>
        <p>Contacts are managed through their parent Account.</p>
        <a class="btn btn--primary" routerLink="/accounts">Browse Accounts</a>
      </div>
    </div>
  `,
  styles: [`
    .page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .page-title  { font-size: 20px; font-weight: 600; margin: 0; color: #24292f; }
    .empty-state a { margin-top: 12px; }
  `],
})
export class ContactListComponent {}
