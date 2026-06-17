import { Component, inject, signal, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CurrencyPipe, DatePipe }             from '@angular/common';
import { MatDialog }                          from '@angular/material/dialog';
import { switchMap }                          from 'rxjs/operators';
import { AccountService, ContactService }     from '../../../core/services/account.service';
import { OpportunityService }                 from '../../../core/services/opportunity.service';
import { ActivityService }                    from '../../../core/services/activity.service';
import { StatusBadgeComponent }               from '../../../shared/components/status-badge/status-badge.component';
import { RelativeTimePipe }                   from '../../../shared/pipes/relative-time.pipe';
import { AccountFormDialogComponent }         from '../account-form-dialog/account-form-dialog.component';
import { ConfirmDialogComponent }             from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { Account, Contact }                   from '../../../core/models/account.models';
import { Opportunity }                        from '../../../core/models/opportunity.models';
import { Activity }                           from '../../../core/models/activity.models';

type TabKey = 'contacts' | 'opportunities' | 'activities';

@Component({
  selector: 'app-account-detail',
  standalone: true,
  imports: [RouterLink, CurrencyPipe, DatePipe, StatusBadgeComponent, RelativeTimePipe],
  template: `
    @if (loading()) {
      <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
    } @else if (!account()) {
      <div class="empty-state"><i class="ti ti-alert-circle"></i><p>Account not found</p></div>
    } @else {
      <div class="detail-header">
        <a class="btn btn--ghost" routerLink="/accounts"><i class="ti ti-arrow-left"></i> Accounts</a>
        <div class="detail-header-title">
          <div class="avatar">{{ account()!.name.slice(0,2).toUpperCase() }}</div>
          <h2>{{ account()!.name }}</h2>
          @if (account()!.industryId) {
            <span class="badge badge--default">{{ account()!.industryId }}</span>
          }
        </div>
        <div class="detail-header-actions">
          <button class="btn btn--ghost" (click)="openEdit()"><i class="ti ti-pencil"></i> Edit</button>
          <button class="btn btn--danger" (click)="deleteAccount()"><i class="ti ti-trash"></i> Delete</button>
        </div>
      </div>

      <!-- KPI row -->
      <div class="account-kpi">
        <div class="stat-card">
          <div class="stat-card__value">{{ contacts().length }}</div>
          <div class="stat-card__label">Contacts</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__value">{{ opportunities().length }}</div>
          <div class="stat-card__label">Opportunities</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__value">
            {{ pipelineTotal() | currency:'USD':'symbol':'1.0-0' }}
          </div>
          <div class="stat-card__label">Pipeline Value</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__value">{{ activities().length }}</div>
          <div class="stat-card__label">Activities</div>
        </div>
      </div>

      <div class="detail-body">
        <!-- Left info panel -->
        <section class="crm-card info-panel">
          <dl class="info-list">
            <dt>Website</dt>
            <dd>
              @if (account()!.website) {
                <a [href]="account()!.website" target="_blank" rel="noopener">{{ account()!.website }}</a>
              } @else { — }
            </dd>
            <dt>Phone</dt>
            <dd>{{ account()!.phone ?? '—' }}</dd>
            <dt>Employees</dt>
            <dd>{{ account()!.employeeCount ?? '—' }}</dd>
            <dt>Revenue</dt>
            <dd>{{ account()!.annualRevenue != null ? (account()!.annualRevenue | currency:'USD':'symbol':'1.0-0') : '—' }}</dd>
            <dt>Created</dt>
            <dd>{{ account()!.createdAt | date:'mediumDate' }}</dd>
          </dl>
          @if (account()!.description) {
            <hr />
            <p class="description-text">{{ account()!.description }}</p>
          }
        </section>

        <!-- Tabbed section -->
        <div class="tabs-panel">
          <div class="tab-bar">
            @for (tab of tabs; track tab.key) {
              <button class="tab-btn" [class.tab-btn--active]="activeTab() === tab.key"
                      (click)="activeTab.set(tab.key)">
                {{ tab.label }}
              </button>
            }
          </div>

          @if (activeTab() === 'contacts') {
            <div class="crm-card tab-content">
              @if (contacts().length === 0) {
                <div class="empty-state"><i class="ti ti-user-circle"></i><p>No contacts</p></div>
              } @else {
                <table class="crm-table">
                  <thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Title</th></tr></thead>
                  <tbody>
                    @for (c of contacts(); track c.id) {
                      <tr>
                        <td>{{ c.firstName }} {{ c.lastName }}</td>
                        <td>{{ c.email ?? '—' }}</td>
                        <td>{{ c.phoneMobile ?? c.phoneWork ?? '—' }}</td>
                        <td>{{ c.title ?? '—' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              }
            </div>
          }

          @if (activeTab() === 'opportunities') {
            <div class="crm-card tab-content">
              @if (opportunities().length === 0) {
                <div class="empty-state"><i class="ti ti-chart-bar"></i><p>No opportunities</p></div>
              } @else {
                <table class="crm-table">
                  <thead><tr><th>Name</th><th>Stage</th><th>Amount</th><th>Close Date</th></tr></thead>
                  <tbody>
                    @for (o of opportunities(); track o.id) {
                      <tr [routerLink]="['/opportunities']" style="cursor:pointer">
                        <td>{{ o.name }}</td>
                        <td>{{ o.stageName ?? '—' }}</td>
                        <td>{{ o.amount | currency:'USD':'symbol':'1.0-0' }}</td>
                        <td>{{ o.closeDate | date:'mediumDate' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              }
            </div>
          }

          @if (activeTab() === 'activities') {
            <div class="crm-card tab-content">
              @if (activities().length === 0) {
                <div class="empty-state"><i class="ti ti-calendar"></i><p>No activities</p></div>
              } @else {
                <div class="timeline">
                  @for (a of activities(); track a.id) {
                    <div class="timeline-item">
                      <div class="timeline-icon"><i class="ti ti-{{ actIcon(a.activityType) }}"></i></div>
                      <div class="timeline-content">
                        <div class="timeline-title">{{ a.subject }}</div>
                        <div class="timeline-meta">{{ a.activityType }} · {{ a.activityDate | relativeTime }}</div>
                      </div>
                    </div>
                  }
                </div>
              }
            </div>
          }
        </div>
      </div>
    }
  `,
  styles: [`
    .detail-header {
      display: flex; align-items: center; gap: 12px; margin-bottom: 20px; flex-wrap: wrap;
    }
    .detail-header-title { display: flex; align-items: center; gap: 10px; flex: 1; }
    .detail-header-title h2 { font-size: 20px; font-weight: 600; margin: 0; }
    .detail-header-actions { display: flex; gap: 8px; }
    .account-kpi {
      display: grid; grid-template-columns: repeat(4,1fr); gap: 16px; margin-bottom: 20px;
    }
    .detail-body { display: grid; grid-template-columns: 260px 1fr; gap: 20px; }
    .info-panel { align-self: start; }
    .info-list { display: grid; grid-template-columns: 90px 1fr; gap: 8px 12px; margin: 0; font-size: 13px; }
    .info-list dt { font-weight: 500; color: #57606a; }
    .info-list dd { margin: 0; color: #24292f; overflow-wrap: anywhere; }
    hr { border: none; border-top: 1px solid var(--crm-border); margin: 14px 0; }
    .description-text { font-size: 13px; color: #57606a; line-height: 1.6; margin: 0; }
    .tab-bar { display: flex; gap: 0; border-bottom: 2px solid var(--crm-border); margin-bottom: 16px; }
    .tab-btn {
      background: none; border: none; padding: 10px 18px; font-size: 14px;
      color: #57606a; cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -2px;
    }
    .tab-btn:hover { color: #24292f; }
    .tab-btn--active { color: var(--crm-blue); border-bottom-color: var(--crm-blue); font-weight: 500; }
    .tab-content { padding: 16px; }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AccountDetailComponent implements OnInit {
  private route   = inject(ActivatedRoute);
  private router  = inject(Router);
  private svc     = inject(AccountService);
  private contSvc = inject(ContactService);
  private oppSvc  = inject(OpportunityService);
  private actSvc  = inject(ActivityService);
  private dialog  = inject(MatDialog);

  account       = signal<Account | null>(null);
  contacts      = signal<Contact[]>([]);
  opportunities = signal<Opportunity[]>([]);
  activities    = signal<Activity[]>([]);
  loading       = signal(true);
  activeTab     = signal<TabKey>('contacts');

  tabs = [
    { key: 'contacts'      as TabKey, label: 'Contacts'      },
    { key: 'opportunities' as TabKey, label: 'Opportunities' },
    { key: 'activities'    as TabKey, label: 'Activities'    },
  ];

  pipelineTotal = () =>
    this.opportunities().reduce((s, o) => s + (o.amount ?? 0), 0);

  ngOnInit(): void {
    this.route.params.pipe(switchMap(p => this.svc.getById(p['id']))).subscribe({
      next: acc => {
        this.account.set(acc);
        this.loading.set(false);
        this.contSvc.listByAccount(acc.id).subscribe(r => this.contacts.set(r.data));
        this.oppSvc.listByAccount(acc.id).subscribe(r => this.opportunities.set(r.data));
        this.actSvc.list({ entityType: 'ACCOUNT', entityId: acc.id, pageSize: 20 })
          .subscribe(r => this.activities.set(r.data));
      },
      error: () => this.loading.set(false),
    });
  }

  openEdit(): void {
    this.dialog.open(AccountFormDialogComponent, { width: '520px', data: this.account() })
      .afterClosed().subscribe(saved => {
        if (saved) this.svc.getById(this.account()!.id).subscribe(a => this.account.set(a));
      });
  }

  deleteAccount(): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Account', message: `Delete "${this.account()!.name}"?`, confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(this.account()!.id).subscribe(() => this.router.navigate(['/accounts']));
    });
  }

  actIcon(type: string): string {
    const map: Record<string, string> = {
      CALL: 'phone', EMAIL: 'mail', MEETING: 'users', NOTE: 'note',
      TASK: 'checkbox', DEMO: 'presentation',
    };
    return map[type] ?? 'calendar';
  }
}
