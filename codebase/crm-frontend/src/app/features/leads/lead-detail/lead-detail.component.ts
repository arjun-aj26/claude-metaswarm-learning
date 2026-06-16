import { Component, inject, signal, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DatePipe }                           from '@angular/common';
import { MatDialog }                          from '@angular/material/dialog';
import { switchMap }                          from 'rxjs/operators';
import { LeadService }                        from '../../../core/services/lead.service';
import { ActivityService }                    from '../../../core/services/activity.service';
import { StatusBadgeComponent }               from '../../../shared/components/status-badge/status-badge.component';
import { RelativeTimePipe }                   from '../../../shared/pipes/relative-time.pipe';
import { LeadFormDialogComponent }            from '../lead-form-dialog/lead-form-dialog.component';
import { ConfirmDialogComponent }             from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { Lead }                               from '../../../core/models/lead.models';
import { Activity }                           from '../../../core/models/activity.models';

@Component({
  selector: 'app-lead-detail',
  standalone: true,
  imports: [RouterLink, DatePipe, StatusBadgeComponent, RelativeTimePipe],
  template: `
    @if (loading()) {
      <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
    } @else if (!lead()) {
      <div class="empty-state"><i class="ti ti-alert-circle"></i><p>Lead not found</p></div>
    } @else {
      <div class="detail-header">
        <a class="btn btn--ghost" routerLink="/leads"><i class="ti ti-arrow-left"></i> Leads</a>
        <h2>{{ lead()!.firstName }} {{ lead()!.lastName }}</h2>
        <div class="detail-header-actions">
          <button class="btn btn--ghost" (click)="openEdit()"><i class="ti ti-pencil"></i> Edit</button>
          <button class="btn btn--danger" (click)="deleteLead()"><i class="ti ti-trash"></i> Delete</button>
        </div>
      </div>

      <div class="detail-grid">
        <!-- Info card -->
        <section class="crm-card">
          <h3 class="card-section-title">Lead Information</h3>
          <dl class="info-list">
            <dt>Status</dt>
            <dd><app-status-badge [status]="lead()!.status" /></dd>

            <dt>Email</dt>
            <dd>{{ lead()!.email }}</dd>

            <dt>Phone</dt>
            <dd>{{ lead()!.phone ?? '—' }}</dd>

            <dt>Company</dt>
            <dd>{{ lead()!.company ?? '—' }}</dd>

            <dt>Title</dt>
            <dd>{{ lead()!.title ?? '—' }}</dd>

            <dt>Rating</dt>
            <dd>{{ lead()!.rating ?? '—' }}</dd>

            <dt>Lead Score</dt>
            <dd>
              @if (lead()!.leadScore != null) {
                <span class="score-pill score-pill--{{ scoreClass(lead()!.leadScore!) }}">
                  {{ lead()!.leadScore }}
                </span>
              } @else { — }
            </dd>

            <dt>Source</dt>
            <dd>{{ lead()!.source ?? '—' }}</dd>

            <dt>Created</dt>
            <dd>{{ lead()!.createdAt | date:'medium' }}</dd>
          </dl>
        </section>

        <!-- Notes + Activities -->
        <div class="detail-right">
          @if (lead()!.notes) {
            <section class="crm-card">
              <h3 class="card-section-title">Notes</h3>
              <p class="notes-text">{{ lead()!.notes }}</p>
            </section>
          }

          <section class="crm-card">
            <h3 class="card-section-title">Activity Timeline</h3>
            @if (activities().length === 0) {
              <div class="empty-state"><i class="ti ti-calendar"></i><p>No activities</p></div>
            } @else {
              <div class="timeline">
                @for (act of activities(); track act.id) {
                  <div class="timeline-item">
                    <div class="timeline-icon"><i class="ti ti-{{ actIcon(act.activityType) }}"></i></div>
                    <div class="timeline-content">
                      <div class="timeline-title">{{ act.subject }}</div>
                      <div class="timeline-meta">{{ act.activityType }} · {{ act.activityDate | relativeTime }}</div>
                    </div>
                  </div>
                }
              </div>
            }
          </section>
        </div>
      </div>
    }
  `,
  styles: [`
    .detail-header {
      display: flex; align-items: center; gap: 12px; margin-bottom: 20px;
    }
    .detail-header h2 { font-size: 20px; font-weight: 600; margin: 0; flex: 1; }
    .detail-header-actions { display: flex; gap: 8px; }
    .detail-grid { display: grid; grid-template-columns: 320px 1fr; gap: 20px; }
    .card-section-title { font-size: 14px; font-weight: 600; margin: 0 0 14px; color: #24292f; }
    .info-list { display: grid; grid-template-columns: 100px 1fr; gap: 8px 12px; margin: 0; font-size: 13px; }
    .info-list dt { font-weight: 500; color: #57606a; }
    .info-list dd { margin: 0; color: #24292f; }
    .detail-right { display: flex; flex-direction: column; gap: 20px; }
    .notes-text { font-size: 14px; color: #57606a; line-height: 1.6; margin: 0; }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class LeadDetailComponent implements OnInit {
  private route   = inject(ActivatedRoute);
  private router  = inject(Router);
  private svc     = inject(LeadService);
  private actSvc  = inject(ActivityService);
  private dialog  = inject(MatDialog);

  lead       = signal<Lead | null>(null);
  activities = signal<Activity[]>([]);
  loading    = signal(true);

  ngOnInit(): void {
    this.route.params.pipe(
      switchMap(p => this.svc.getById(p['id']))
    ).subscribe({
      next: lead => {
        this.lead.set(lead);
        this.loading.set(false);
        this.actSvc.list({ entityType: 'LEAD', entityId: lead.id, pageSize: 20 })
          .subscribe(r => this.activities.set(r.data));
      },
      error: () => this.loading.set(false),
    });
  }

  openEdit(): void {
    this.dialog.open(LeadFormDialogComponent, { width: '560px', data: this.lead() })
      .afterClosed().subscribe(saved => {
        if (saved) this.svc.getById(this.lead()!.id).subscribe(l => this.lead.set(l));
      });
  }

  deleteLead(): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Lead', message: 'Delete this lead? This cannot be undone.', confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(this.lead()!.id).subscribe(() => this.router.navigate(['/leads']));
    });
  }

  scoreClass(score: number): string {
    if (score >= 70) return 'high';
    if (score >= 40) return 'mid';
    return 'low';
  }

  actIcon(type: string): string {
    const map: Record<string, string> = {
      CALL: 'phone', EMAIL: 'mail', MEETING: 'users',
      NOTE: 'note', TASK: 'checkbox', DEMO: 'presentation',
    };
    return map[type] ?? 'calendar';
  }
}
