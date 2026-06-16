import { Component, inject, signal, OnInit } from '@angular/core';
import { RouterLink }                        from '@angular/router';
import { MatDialog }                         from '@angular/material/dialog';
import { AccountService }                    from '../../../core/services/account.service';
import { RelativeTimePipe }                  from '../../../shared/pipes/relative-time.pipe';
import { Account }                           from '../../../core/models/account.models';
import { AccountFormDialogComponent }        from '../account-form-dialog/account-form-dialog.component';
import { ConfirmDialogComponent }            from '../../../shared/components/confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-account-list',
  standalone: true,
  imports: [RouterLink, RelativeTimePipe],
  template: `
    <div class="page-header">
      <h2 class="page-title">Accounts</h2>
      <button class="btn btn--primary" (click)="openCreate()">
        <i class="ti ti-plus"></i> New Account
      </button>
    </div>

    <div class="crm-card">
      @if (loading()) {
        <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
      } @else if (accounts().length === 0) {
        <div class="empty-state">
          <i class="ti ti-building"></i>
          <p>No accounts yet</p>
        </div>
      } @else {
        <table class="crm-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Industry</th>
              <th>Website</th>
              <th>Employees</th>
              <th>Created</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (acc of accounts(); track acc.id) {
              <tr>
                <td><a [routerLink]="['/accounts', acc.id]">{{ acc.name }}</a></td>
                <td>{{ acc.industry ?? '—' }}</td>
                <td>
                  @if (acc.website) {
                    <a [href]="acc.website" target="_blank" rel="noopener">{{ acc.website }}</a>
                  } @else { — }
                </td>
                <td>{{ acc.numberOfEmployees ?? '—' }}</td>
                <td>{{ acc.createdAt | relativeTime }}</td>
                <td class="actions-cell">
                  <button class="btn btn--ghost btn--icon" (click)="openEdit(acc)">
                    <i class="ti ti-pencil"></i>
                  </button>
                  <button class="btn btn--ghost btn--icon" (click)="deleteAccount(acc)">
                    <i class="ti ti-trash"></i>
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }

      <div class="pagination">
        <button class="btn btn--ghost" [disabled]="page() <= 1" (click)="prevPage()">
          <i class="ti ti-chevron-left"></i> Prev
        </button>
        <span>Page {{ page() }}</span>
        <button class="btn btn--ghost" [disabled]="!hasMore()" (click)="nextPage()">
          Next <i class="ti ti-chevron-right"></i>
        </button>
      </div>
    </div>
  `,
  styles: [`
    .page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .page-title  { font-size: 20px; font-weight: 600; margin: 0; color: #24292f; }
    .actions-cell { display: flex; gap: 4px; }
    .pagination { display: flex; align-items: center; justify-content: center; gap: 16px; padding: 16px; font-size: 14px; }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AccountListComponent implements OnInit {
  private svc    = inject(AccountService);
  private dialog = inject(MatDialog);

  accounts = signal<Account[]>([]);
  loading  = signal(false);
  page     = signal(1);
  hasMore  = signal(false);

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.loading.set(true);
    this.svc.list({ page: this.page(), pageSize: 20 }).subscribe({
      next: r => {
        this.accounts.set(r.data);
        const pg = r.meta?.pagination;
        this.hasMore.set(pg ? pg.totalItems > pg.pageSize * pg.page : false);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  prevPage(): void { if (this.page() > 1) { this.page.update(p => p - 1); this.reload(); } }
  nextPage(): void { this.page.update(p => p + 1); this.reload(); }

  openCreate(): void {
    this.dialog.open(AccountFormDialogComponent, { width: '520px' })
      .afterClosed().subscribe(saved => { if (saved) this.reload(); });
  }

  openEdit(acc: Account): void {
    this.dialog.open(AccountFormDialogComponent, { width: '520px', data: acc })
      .afterClosed().subscribe(saved => { if (saved) this.reload(); });
  }

  deleteAccount(acc: Account): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Account', message: `Delete "${acc.name}"? This cannot be undone.`, confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(acc.id).subscribe(() => this.reload());
    });
  }
}
