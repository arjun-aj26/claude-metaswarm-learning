import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule }                       from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { ActivityService } from '../../../core/services/activity.service';
import { Task, TaskRequest, TaskPriority, TaskStatus, RelatedEntityType } from '../../../core/models/activity.models';

@Component({
  selector: 'app-task-form-dialog',
  standalone: true,
  imports: [FormsModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit Task' : 'New Task' }}</h2>
    <mat-dialog-content>
      <form #f="ngForm" class="task-form">
        <div class="field">
          <label>Title *</label>
          <input name="title" [(ngModel)]="req.title" required />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Priority</label>
            <select name="priority" [(ngModel)]="req.priority">
              @for (p of priorities; track p) { <option [value]="p">{{ p }}</option> }
            </select>
          </div>
          <div class="field">
            <label>Status</label>
            <select name="status" [(ngModel)]="req.status">
              @for (s of statuses; track s) { <option [value]="s">{{ s.replace('_',' ') }}</option> }
            </select>
          </div>
        </div>

        <div class="form-row">
          <div class="field">
            <label>Due Date</label>
            <input name="dueDate" type="date" [(ngModel)]="req.dueDate" />
          </div>
          <div class="field">
            <label>Related To</label>
            <select name="relatedEntityType" [(ngModel)]="req.relatedEntityType">
              <option value="">— None —</option>
              @for (e of entityTypes; track e) { <option [value]="e">{{ e }}</option> }
            </select>
          </div>
        </div>

        <div class="field">
          <label>Description</label>
          <textarea name="description" [(ngModel)]="req.description" rows="3"></textarea>
        </div>

        @if (error()) {
          <div class="form-error">{{ error() }}</div>
        }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button class="btn btn--ghost" mat-dialog-close>Cancel</button>
      <button class="btn btn--primary" (click)="submit(f)" [disabled]="saving()">
        {{ saving() ? 'Saving…' : (isEdit ? 'Save changes' : 'Create Task') }}
      </button>
    </mat-dialog-actions>
  `,
  styles: [`
    .task-form { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
    .form-row  { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .field     { display: flex; flex-direction: column; gap: 5px; }
    .field label { font-size: 12px; font-weight: 500; color: #57606a; }
    .field input, .field select, .field textarea {
      border: 1px solid var(--crm-border); border-radius: 6px;
      padding: 8px 10px; font-size: 14px; font-family: inherit; outline: none; resize: vertical;
    }
    .field input:focus, .field select:focus, .field textarea:focus { border-color: var(--crm-blue); }
    .form-error {
      background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c;
      border-radius: 6px; padding: 10px 14px; font-size: 13px;
    }
  `],
})
export class TaskFormDialogComponent implements OnInit {
  private svc = inject(ActivityService);
  private ref = inject(MatDialogRef<TaskFormDialogComponent>);
  data        = inject<Task | null>(MAT_DIALOG_DATA);

  isEdit = false;
  saving = signal(false);
  error  = signal('');

  priorities:  TaskPriority[]       = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  statuses:    TaskStatus[]         = ['OPEN', 'IN_PROGRESS', 'WAITING', 'COMPLETED', 'CANCELLED'];
  entityTypes: RelatedEntityType[]  = ['ACCOUNT', 'CONTACT', 'LEAD', 'OPPORTUNITY'];

  req: TaskRequest = { title: '', priority: 'MEDIUM', status: 'OPEN' } as TaskRequest;

  ngOnInit(): void {
    if (this.data) {
      this.isEdit = true;
      const d = this.data;
      this.req = {
        title:             d.title,
        priority:          d.priority,
        status:            d.status,
        dueDate:           d.dueDate ?? '',
        description:       d.description ?? '',
        relatedEntityType: d.relatedEntityType,
        relatedEntityId:   d.relatedEntityId,
      };
    }
  }

  submit(f: { valid: boolean }): void {
    if (!f.valid) return;
    this.saving.set(true);
    this.error.set('');
    const op = this.isEdit
      ? this.svc.updateTask(this.data!.id, this.req)
      : this.svc.createTask(this.req);
    op.subscribe({
      next: () => this.ref.close(true),
      error: (err: { error?: { message?: string } }) => {
        this.saving.set(false);
        this.error.set(err?.error?.message ?? 'Failed to save task.');
      },
    });
  }
}
