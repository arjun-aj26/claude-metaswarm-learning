import { Component, inject, signal, OnInit } from '@angular/core';
import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink }                        from '@angular/router';
import { LeadService }                       from '../../core/services/lead.service';
import { OpportunityService }               from '../../core/services/opportunity.service';
import { ActivityService }                  from '../../core/services/activity.service';
import { Lead }                              from '../../core/models/lead.models';
import { Opportunity }                       from '../../core/models/opportunity.models';
import { Activity }                          from '../../core/models/activity.models';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, DecimalPipe, RouterLink],
  template: `
    <div class="dashboard">
      <h2 class="page-title">Dashboard</h2>

      <!-- KPI stat cards -->
      <div class="stat-grid">
        <div class="stat-card">
          <div class="stat-card__icon stat-card__icon--blue">
            <i class="ti ti-users"></i>
          </div>
          <div class="stat-card__body">
            <div class="stat-card__value">{{ totalLeads() | number }}</div>
            <div class="stat-card__label">Total Leads</div>
          </div>
        </div>

        <div class="stat-card">
          <div class="stat-card__icon stat-card__icon--green">
            <i class="ti ti-currency-dollar"></i>
          </div>
          <div class="stat-card__body">
            <div class="stat-card__value">{{ pipelineValue() | currency:'USD':'symbol':'1.0-0' }}</div>
            <div class="stat-card__label">Pipeline Value</div>
          </div>
        </div>

        <div class="stat-card">
          <div class="stat-card__icon stat-card__icon--amber">
            <i class="ti ti-chart-bar"></i>
          </div>
          <div class="stat-card__body">
            <div class="stat-card__value">{{ openOpportunities() | number }}</div>
            <div class="stat-card__label">Open Opportunities</div>
          </div>
        </div>

        <div class="stat-card">
          <div class="stat-card__icon stat-card__icon--purple">
            <i class="ti ti-calendar-event"></i>
          </div>
          <div class="stat-card__body">
            <div class="stat-card__value">{{ activitiesThisWeek() | number }}</div>
            <div class="stat-card__label">Activities This Week</div>
          </div>
        </div>
      </div>

      <!-- Recent leads + Recent activities -->
      <div class="dashboard-grid">
        <section class="crm-card">
          <div class="crm-card__header">
            <h3>Recent Leads</h3>
            <a class="btn btn--ghost" routerLink="/leads">View all</a>
          </div>
          @if (recentLeads().length === 0) {
            <div class="empty-state">
              <i class="ti ti-users"></i>
              <p>No leads yet</p>
            </div>
          } @else {
            <table class="crm-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Company</th>
                  <th>Status</th>
                  <th>Score</th>
                </tr>
              </thead>
              <tbody>
                @for (lead of recentLeads(); track lead.id) {
                  <tr [routerLink]="['/leads', lead.id]" style="cursor:pointer">
                    <td>{{ lead.firstName }} {{ lead.lastName }}</td>
                    <td>{{ lead.companyName ?? '—' }}</td>
                    <td><span class="badge badge--{{ statusClass(lead.status) }}">{{ lead.status }}</span></td>
                    <td>
                      @if (lead.score != null) {
                        <span class="score-pill score-pill--{{ scoreClass(lead.score) }}">{{ lead.score }}</span>
                      } @else { — }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </section>

        <section class="crm-card">
          <div class="crm-card__header">
            <h3>Recent Activities</h3>
            <a class="btn btn--ghost" routerLink="/activities">View all</a>
          </div>
          @if (recentActivities().length === 0) {
            <div class="empty-state">
              <i class="ti ti-calendar"></i>
              <p>No activities yet</p>
            </div>
          } @else {
            <div class="timeline">
              @for (activity of recentActivities(); track activity.id) {
                <div class="timeline-item">
                  <div class="timeline-icon"><i class="ti ti-{{ activityIcon(activity.activityType) }}"></i></div>
                  <div class="timeline-content">
                    <div class="timeline-title">{{ activity.subject }}</div>
                    <div class="timeline-meta">{{ activity.activityType }} · {{ activity.activityDate | date:'MMM d, h:mm a' }}</div>
                  </div>
                </div>
              }
            </div>
          }
        </section>
      </div>
    </div>
  `,
  styles: [`
    .page-title { font-size: 20px; font-weight: 600; margin: 0 0 20px; color: #24292f; }
    .stat-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
      gap: 16px;
      margin-bottom: 24px;
    }
    .stat-card__icon {
      width: 44px; height: 44px;
      border-radius: 10px;
      display: flex; align-items: center; justify-content: center;
      font-size: 22px;
      margin-bottom: 12px;
    }
    .stat-card__icon--blue   { background: #dbeafe; color: var(--crm-blue); }
    .stat-card__icon--green  { background: #dcfce7; color: #16a34a; }
    .stat-card__icon--amber  { background: #fef3c7; color: #d97706; }
    .stat-card__icon--purple { background: #ede9fe; color: #7c3aed; }
    .stat-card__value { font-size: 24px; font-weight: 700; color: #24292f; }
    .stat-card__label { font-size: 13px; color: #57606a; }

    .dashboard-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 20px;
    }
    @media (max-width: 900px) { .dashboard-grid { grid-template-columns: 1fr; } }
    .crm-card__header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .crm-card__header h3 { font-size: 15px; font-weight: 600; margin: 0; }
  `],
})
export class DashboardComponent implements OnInit {
  private leadSvc   = inject(LeadService);
  private oppSvc    = inject(OpportunityService);
  private actSvc    = inject(ActivityService);

  recentLeads       = signal<Lead[]>([]);
  recentActivities  = signal<Activity[]>([]);
  totalLeads        = signal(0);
  pipelineValue     = signal(0);
  openOpportunities = signal(0);
  activitiesThisWeek= signal(0);

  ngOnInit(): void {
    this.leadSvc.list({ page: 1, pageSize: 5 }).subscribe(r => {
      this.recentLeads.set(r.data);
      this.totalLeads.set(r.meta?.pagination?.totalElements ?? r.data.length);
    });

    this.oppSvc.list({ page: 1, pageSize: 100 }).subscribe(r => {
      const opps = r.data as Opportunity[];
      this.openOpportunities.set(r.meta?.pagination?.totalElements ?? opps.length);
      this.pipelineValue.set(opps.reduce((s, o) => s + (o.amount ?? 0), 0));
    });

    this.actSvc.list({ page: 1, pageSize: 5 }).subscribe(r => {
      this.recentActivities.set(r.data);
      this.activitiesThisWeek.set(r.meta?.pagination?.totalElements ?? 0);
    });
  }

  statusClass(status: string): string {
    const map: Record<string, string> = {
      NEW: 'blue', CONTACTED: 'amber', WORKING: 'orange',
      QUALIFIED: 'green', UNQUALIFIED: 'red', CONVERTED: 'purple', RECYCLED: 'default',
    };
    return map[status] ?? 'default';
  }

  scoreClass(score: number): string {
    if (score >= 70) return 'high';
    if (score >= 40) return 'mid';
    return 'low';
  }

  activityIcon(type: string): string {
    const map: Record<string, string> = {
      CALL: 'phone', EMAIL: 'mail', MEETING: 'users',
      NOTE: 'note', TASK: 'checkbox', DEMO: 'presentation',
    };
    return map[type] ?? 'calendar';
  }
}
