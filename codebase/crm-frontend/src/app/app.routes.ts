import { Routes }    from '@angular/router';
import { authGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login/login.component').then(m => m.LoginComponent),
  },
  {
    path: '',
    loadComponent: () =>
      import('./layout/shell/shell.component').then(m => m.ShellComponent),
    canActivate: [authGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent),
      },
      {
        path: 'leads',
        loadComponent: () =>
          import('./features/leads/lead-list/lead-list.component').then(m => m.LeadListComponent),
      },
      {
        path: 'leads/:id',
        loadComponent: () =>
          import('./features/leads/lead-detail/lead-detail.component').then(m => m.LeadDetailComponent),
      },
      {
        path: 'accounts',
        loadComponent: () =>
          import('./features/accounts/account-list/account-list.component').then(m => m.AccountListComponent),
      },
      {
        path: 'accounts/:id',
        loadComponent: () =>
          import('./features/accounts/account-detail/account-detail.component').then(m => m.AccountDetailComponent),
      },
      {
        path: 'contacts',
        loadComponent: () =>
          import('./features/contacts/contact-list/contact-list.component').then(m => m.ContactListComponent),
      },
      {
        path: 'opportunities',
        loadComponent: () =>
          import('./features/opportunities/opportunity-board/opportunity-board.component').then(m => m.OpportunityBoardComponent),
      },
      {
        path: 'activities',
        loadComponent: () =>
          import('./features/activities/activity-feed/activity-feed.component').then(m => m.ActivityFeedComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
