import { Component, inject, signal, OnInit } from '@angular/core';
import { RouterLink }                        from '@angular/router';
import { FormsModule }                       from '@angular/forms';
import { MatDialog }                         from '@angular/material/dialog';
import { LeadService }                       from '../../../core/services/lead.service';
import { StatusBadgeComponent }              from '../../../shared/components/status-badge/status-badge.component';
import { RelativeTimePipe }                  from '../../../shared/pipes/relative-time.pipe';
import { Lead, LeadStatus }                  from '../../../core/models/lead.models';
import { LeadFormDialogComponent }           from '../lead-form-dialog/lead-form-dialog.component';
import { ConfirmDialogComponent }            from '../../../shared/components/confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-lead-list',
  standalone: true,
  imports: [RouterLink, FormsModule, StatusBadgeComponent, RelativeTimePipe],
  template: `
    <div class="page-header">
      <h2 class="page-title">Leads</h2>
      <button class="btn btn--primary" (click)="openCreate()">
        <i class="ti ti-plus"></i> New Lead
      </button>
    </div>

    <!-- Filters -->
    <div class="crm-card filter-bar">
      <input class="search-input" type="search" placeholder="Search…" [(ngModel)]="search"
             (input)="reload()" />
      <select [(ngModel)]="statusFilter" (change)="reload()">
        <option value="">All statuses</option>
        @for (s of statuses; track s) {
          <option [value]="s">{{ s }}</option>
        }
      </select>
    </div>

    <div class="crm-card">
      @if (loading()) {
        <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
      } @else if (leads().length === 0) {
        <div class="empty-state">
          <i class="ti ti-users"></i>
          <p>No leads found</p>
        </div>
      } @else {
        <table class="crm-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Email</th>
              <th>Company</th>
              <th>Status</th>
              <th>Score</th>
              <th>Created</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (lead of leads(); track lead.id) {
              <tr>
                <td>
                  <a [routerLink]="['/leads', lead.id]">{{ lead.firstName }} {{ lead.lastName }}</a>
                </td>
                <td>{{ lead.email }}</td>
                <td>{{ lead.company ?? '—' }}</td>
                <td><app-status-badge [status]="lead.status" /></td>
                <td>
                  @if (lead.leadScore != null) {
                    <span class="score-pill score-pill--{{ scoreClass(lead.leadScore) }}">{{ lead.leadScore }}</span>
                  } @else { — }
                </td>
                <td>{{ lead.createdAt | relativeTime }}</td>
                <td class="actions-cell">
                  <button class="btn btn--ghost btn--icon" title="Edit" (click)="openEdit(lead)">
                    <i class="ti ti-pencil"></i>
                  </button>
                  <button class="btn btn--ghost btn--icon" title="Delete" (click)="deleteLead(lead)">
                    <i class="ti ti-trash"></i>
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }

      <!-- Pagination -->
      <div class="pagination">
        <button class="btn btn--ghost" [disabled]="page() <= 1" (click)="prevPage()">
          <i class="ti ti-chevron-left"></i> Prev
        </button>
        <span>Page {{ page() }} of {{ totalPages() }}</span>
        <button class="btn btn--ghost" [disabled]="page() >= totalPages()" (click)="nextPage()">
          Next <i class="ti ti-chevron-right"></i>
        </button>
      </div>
    </div>
  `,
  styles: [`
    .page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .page-title  { font-size: 20px; font-weight: 600; margin: 0; color: #24292f; }
    .filter-bar  { display: flex; gap: 12px; margin-bottom: 16px; padding: 12px 16px; align-items: center; }
    .filter-bar select {
      border: 1px solid var(--crm-border);
      border-radius: 6px;
      padding: 7px 10px;
      font-size: 14px;
    }
    .actions-cell { display: flex; gap: 4px; }
    .pagination   { display: flex; align-items: center; justify-content: center; gap: 16px; padding: 16px; font-size: 14px; }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class LeadListComponent implements OnInit {
  private svc    = inject(LeadService);
  private dialog = inject(MatDialog);

  leads      = signal<Lead[]>([]);
  loading    = signal(false);
  page       = signal(1);
  totalPages = signal(1);
  search     = '';
  statusFilter: LeadStatus | '' = '';

  statuses: LeadStatus[] = ['NEW', 'CONTACTED', 'QUALIFIED', 'UNQUALIFIED', 'CONVERTED', 'NURTURING'];

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.loading.set(true);
    this.svc.list({
      page: this.page(),
      pageSize: 20,
      status: this.statusFilter || undefined,
    }).subscribe({
      next: r => {
        this.leads.set(r.data);
        const pg = r.meta?.pagination;
        this.totalPages.set(pg ? Math.ceil(pg.totalItems / pg.pageSize) : 1);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  prevPage(): void { if (this.page() > 1) { this.page.update(p => p - 1); this.reload(); } }
  nextPage(): void { if (this.page() < this.totalPages()) { this.page.update(p => p + 1); this.reload(); } }

  openCreate(): void {
    this.dialog.open(LeadFormDialogComponent, { width: '560px' })
      .afterClosed().subscribe(saved => { if (saved) this.reload(); });
  }

  openEdit(lead: Lead): void {
    this.dialog.open(LeadFormDialogComponent, { width: '560px', data: lead })
      .afterClosed().subscribe(saved => { if (saved) this.reload(); });
  }

  deleteLead(lead: Lead): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: {
        title:   'Delete Lead',
        message: `Delete ${lead.firstName} ${lead.lastName}? This cannot be undone.`,
        confirm: 'Delete',
        danger:  true,
      }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(lead.id).subscribe(() => this.reload());
    });
  }

  scoreClass(score: number): string {
    if (score >= 70) return 'high';
    if (score >= 40) return 'mid';
    return 'low';
  }
}
