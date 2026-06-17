import { Component, inject, signal, OnInit } from '@angular/core';
import { DatePipe }                           from '@angular/common';
import { FormsModule }                        from '@angular/forms';
import { MatDialog }                          from '@angular/material/dialog';
import { ActivityService }                    from '../../../core/services/activity.service';
import { StatusBadgeComponent }               from '../../../shared/components/status-badge/status-badge.component';
import { RelativeTimePipe }                   from '../../../shared/pipes/relative-time.pipe';
import { ConfirmDialogComponent }             from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { ActivityFormDialogComponent }        from '../activity-form-dialog/activity-form-dialog.component';
import { TaskFormDialogComponent }            from '../task-form-dialog/task-form-dialog.component';
import { Activity, Task, ActivityType, TaskStatus, TaskPriority } from '../../../core/models/activity.models';

@Component({
  selector: 'app-activity-feed',
  standalone: true,
  imports: [DatePipe, FormsModule, StatusBadgeComponent, RelativeTimePipe],
  template: `
    <div class="page-header">
      <h2 class="page-title">Activities &amp; Tasks</h2>
      <div class="page-header-actions">
        <button class="btn btn--ghost" (click)="openCreateActivity()">
          <i class="ti ti-plus"></i> Log Activity
        </button>
        <button class="btn btn--primary" (click)="openCreateTask()">
          <i class="ti ti-checkbox"></i> New Task
        </button>
      </div>
    </div>

    <!-- Tabs -->
    <div class="tab-bar">
      <button class="tab-btn" [class.tab-btn--active]="activeTab() === 'activities'"
              (click)="activeTab.set('activities')">
        <i class="ti ti-calendar"></i> Activities
      </button>
      <button class="tab-btn" [class.tab-btn--active]="activeTab() === 'tasks'"
              (click)="activeTab.set('tasks')">
        <i class="ti ti-checkbox"></i> Tasks
        @if (overdueTasks() > 0) {
          <span class="badge badge--red">{{ overdueTasks() }}</span>
        }
      </button>
    </div>

    @if (activeTab() === 'activities') {
      <!-- Activity type filter -->
      <div class="filter-row crm-card">
        <select [(ngModel)]="typeFilter" (change)="loadActivities()">
          <option value="">All types</option>
          @for (t of activityTypes; track t) {
            <option [value]="t">{{ t }}</option>
          }
        </select>
      </div>

      <div class="crm-card">
        @if (loadingActivities()) {
          <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
        } @else if (activities().length === 0) {
          <div class="empty-state">
            <i class="ti ti-calendar"></i>
            <p>No activities logged yet</p>
          </div>
        } @else {
          <div class="timeline">
            @for (a of activities(); track a.id) {
              <div class="timeline-item">
                <div class="timeline-icon timeline-icon--{{ typeColor(a.activityType) }}">
                  <i class="ti ti-{{ activityIcon(a.activityType) }}"></i>
                </div>
                <div class="timeline-content">
                  <div class="timeline-header">
                    <span class="timeline-title">{{ a.subject }}</span>
                    <span class="timeline-type badge badge--default">{{ a.activityType }}</span>
                    <div class="timeline-actions">
                      <button class="btn btn--ghost btn--icon btn--xs" title="Edit" (click)="openEditActivity(a)">
                        <i class="ti ti-pencil"></i>
                      </button>
                      <button class="btn btn--ghost btn--icon btn--xs" title="Delete" (click)="deleteActivity(a)">
                        <i class="ti ti-trash"></i>
                      </button>
                    </div>
                  </div>
                  @if (a.description) {
                    <p class="timeline-body">{{ a.description }}</p>
                  }
                  @if (a.aiSummary) {
                    <div class="ai-summary"><i class="ti ti-sparkles"></i> {{ a.aiSummary }}</div>
                  }
                  <div class="timeline-meta">
                    {{ a.activityDate | date:'MMM d, y, h:mm a' }} · {{ a.activityDate | relativeTime }}
                    @if (a.relatedEntityType && a.relatedEntityId) {
                      · {{ a.relatedEntityType }}
                    }
                  </div>
                </div>
              </div>
            }
          </div>
        }
      </div>
    }

    @if (activeTab() === 'tasks') {
      <!-- Task status filter -->
      <div class="filter-row crm-card">
        <select [(ngModel)]="taskStatusFilter" (change)="loadTasks()">
          <option value="">All statuses</option>
          @for (s of taskStatuses; track s) {
            <option [value]="s">{{ s.replace('_', ' ') }}</option>
          }
        </select>
      </div>

      <div class="crm-card">
        @if (loadingTasks()) {
          <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading…</p></div>
        } @else if (tasks().length === 0) {
          <div class="empty-state">
            <i class="ti ti-checkbox"></i>
            <p>No tasks found</p>
          </div>
        } @else {
          <table class="crm-table">
            <thead>
              <tr>
                <th></th>
                <th>Title</th>
                <th>Priority</th>
                <th>Status</th>
                <th>Due Date</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (task of tasks(); track task.id) {
                <tr [class.task-overdue]="isOverdue(task)">
                  <td>
                    <button class="btn btn--ghost btn--icon btn--xs"
                            [title]="task.status === 'COMPLETED' ? 'Completed' : 'Mark complete'"
                            [disabled]="task.status === 'COMPLETED'"
                            (click)="completeTask(task)">
                      <i class="ti {{ task.status === 'COMPLETED' ? 'ti-circle-check-filled' : 'ti-circle' }}"></i>
                    </button>
                  </td>
                  <td>{{ task.title }}</td>
                  <td>
                    <span class="badge badge--{{ priorityColor(task.priority) }}">{{ task.priority }}</span>
                  </td>
                  <td><app-status-badge [status]="task.status" /></td>
                  <td [class.text-red]="isOverdue(task)">
                    @if (task.dueDate) { {{ task.dueDate | date:'MMM d, y' }} } @else { — }
                  </td>
                  <td class="actions-cell">
                    <button class="btn btn--ghost btn--icon btn--xs" (click)="openEditTask(task)">
                      <i class="ti ti-pencil"></i>
                    </button>
                    <button class="btn btn--ghost btn--icon btn--xs" (click)="deleteTask(task)">
                      <i class="ti ti-trash"></i>
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>
    }
  `,
  styles: [`
    .page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .page-title  { font-size: 20px; font-weight: 600; margin: 0; color: #24292f; }
    .page-header-actions { display: flex; gap: 8px; }

    .tab-bar { display: flex; gap: 0; border-bottom: 2px solid var(--crm-border); margin-bottom: 16px; }
    .tab-btn {
      background: none; border: none; padding: 10px 18px; font-size: 14px;
      color: #57606a; cursor: pointer; border-bottom: 2px solid transparent;
      margin-bottom: -2px; display: flex; align-items: center; gap: 6px;
    }
    .tab-btn:hover { color: #24292f; }
    .tab-btn--active { color: var(--crm-blue); border-bottom-color: var(--crm-blue); font-weight: 500; }

    .filter-row { display: flex; gap: 12px; margin-bottom: 16px; padding: 10px 16px; }
    .filter-row select {
      border: 1px solid var(--crm-border); border-radius: 6px; padding: 7px 10px; font-size: 14px;
    }

    .timeline-header { display: flex; align-items: center; gap: 8px; margin-bottom: 4px; }
    .timeline-title  { font-weight: 600; font-size: 14px; flex: 1; }
    .timeline-type   { flex-shrink: 0; }
    .timeline-actions { display: flex; gap: 2px; opacity: 0; transition: opacity 0.15s; }
    .timeline-item:hover .timeline-actions { opacity: 1; }
    .timeline-body   { font-size: 13px; color: #57606a; margin: 0 0 6px; line-height: 1.5; }
    .timeline-meta   { font-size: 12px; color: #8c959f; }
    .ai-summary {
      background: #f0f7ff; border-left: 3px solid var(--crm-accent);
      border-radius: 0 6px 6px 0; padding: 8px 12px; font-size: 13px;
      color: #1e40af; margin: 6px 0; display: flex; gap: 6px; align-items: flex-start;
    }

    .timeline-icon--call    { background: #dcfce7; color: #16a34a; }
    .timeline-icon--email   { background: #dbeafe; color: var(--crm-blue); }
    .timeline-icon--meeting { background: #ede9fe; color: #7c3aed; }
    .timeline-icon--note    { background: #fef3c7; color: #d97706; }
    .timeline-icon--task    { background: #fee2e2; color: #dc2626; }
    .timeline-icon--default { background: var(--crm-bg); color: #57606a; }

    .task-overdue td { color: #dc2626; }
    .text-red { color: #dc2626 !important; }
    .actions-cell { display: flex; gap: 4px; }
    .btn--xs { padding: 2px 4px; }
    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class ActivityFeedComponent implements OnInit {
  private svc    = inject(ActivityService);
  private dialog = inject(MatDialog);

  activities        = signal<Activity[]>([]);
  tasks             = signal<Task[]>([]);
  loadingActivities = signal(false);
  loadingTasks      = signal(false);
  activeTab         = signal<'activities' | 'tasks'>('activities');
  typeFilter        : ActivityType | '' = '';
  taskStatusFilter  : TaskStatus  | '' = '';

  activityTypes: ActivityType[] = [
    'CALL', 'EMAIL', 'MEETING', 'NOTE', 'TASK', 'DEMO', 'SITE_VISIT', 'LINKEDIN', 'SMS', 'OTHER'
  ];
  taskStatuses: TaskStatus[] = ['OPEN', 'IN_PROGRESS', 'WAITING', 'COMPLETED', 'CANCELLED'];

  overdueTasks = () => this.tasks().filter(t => this.isOverdue(t)).length;

  ngOnInit(): void {
    this.loadActivities();
    this.loadTasks();
  }

  loadActivities(): void {
    this.loadingActivities.set(true);
    this.svc.list({ page: 1, pageSize: 50 }).subscribe({
      next: r => { this.activities.set(r.data); this.loadingActivities.set(false); },
      error: () => this.loadingActivities.set(false),
    });
  }

  loadTasks(): void {
    this.loadingTasks.set(true);
    this.svc.listTasks({ page: 1, pageSize: 50 }).subscribe({
      next: r => { this.tasks.set(r.data); this.loadingTasks.set(false); },
      error: () => this.loadingTasks.set(false),
    });
  }

  openCreateActivity(): void {
    this.dialog.open(ActivityFormDialogComponent, { width: '560px' })
      .afterClosed().subscribe(saved => { if (saved) this.loadActivities(); });
  }

  openEditActivity(a: Activity): void {
    this.dialog.open(ActivityFormDialogComponent, { width: '560px', data: a })
      .afterClosed().subscribe(saved => { if (saved) this.loadActivities(); });
  }

  deleteActivity(a: Activity): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Activity', message: `Delete "${a.subject}"?`, confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(a.id).subscribe(() => this.loadActivities());
    });
  }

  openCreateTask(): void {
    this.dialog.open(TaskFormDialogComponent, { width: '520px' })
      .afterClosed().subscribe(saved => { if (saved) this.loadTasks(); });
  }

  openEditTask(t: Task): void {
    this.dialog.open(TaskFormDialogComponent, { width: '520px', data: t })
      .afterClosed().subscribe(saved => { if (saved) this.loadTasks(); });
  }

  completeTask(t: Task): void {
    this.svc.completeTask(t.id).subscribe(() => this.loadTasks());
  }

  deleteTask(t: Task): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Task', message: `Delete "${t.title}"?`, confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.deleteTask(t.id).subscribe(() => this.loadTasks());
    });
  }

  isOverdue(t: Task): boolean {
    if (!t.dueDate || t.status === 'COMPLETED' || t.status === 'CANCELLED') return false;
    return new Date(t.dueDate) < new Date();
  }

  activityIcon(type: string): string {
    const map: Record<string, string> = {
      CALL: 'phone', EMAIL: 'mail', MEETING: 'users', NOTE: 'note',
      TASK: 'checkbox', DEMO: 'presentation', SITE_VISIT: 'map-pin',
      LINKEDIN: 'brand-linkedin', SMS: 'message', OTHER: 'calendar',
    };
    return map[type] ?? 'calendar';
  }

  typeColor(type: string): string {
    const map: Record<string, string> = {
      CALL: 'call', EMAIL: 'email', MEETING: 'meeting', NOTE: 'note', TASK: 'task',
    };
    return map[type] ?? 'default';
  }

  priorityColor(p: TaskPriority): string {
    const map: Record<TaskPriority, string> = {
      LOW: 'default', MEDIUM: 'amber', HIGH: 'orange', URGENT: 'red',
    };
    return map[p] ?? 'default';
  }
}
