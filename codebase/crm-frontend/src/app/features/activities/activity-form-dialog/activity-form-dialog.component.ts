import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule }                       from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { ActivityService }   from '../../../core/services/activity.service';
import { Activity, ActivityRequest, ActivityType, RelatedEntityType } from '../../../core/models/activity.models';

@Component({
  selector: 'app-activity-form-dialog',
  standalone: true,
  imports: [FormsModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit Activity' : 'Log Activity' }}</h2>
    <mat-dialog-content>
      <form #f="ngForm" class="act-form">
        <div class="field">
          <label>Subject *</label>
          <input name="subject" [(ngModel)]="req.subject" required />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Type *</label>
            <select name="activityType" [(ngModel)]="req.activityType" required>
              @for (t of types; track t) { <option [value]="t">{{ t }}</option> }
            </select>
          </div>
          <div class="field">
            <label>Date *</label>
            <input name="activityDate" type="datetime-local" [(ngModel)]="req.activityDate" required />
          </div>
        </div>

        <div class="form-row">
          <div class="field">
            <label>Related To</label>
            <select name="relatedEntityType" [(ngModel)]="req.relatedEntityType">
              <option value="">— None —</option>
              @for (e of entityTypes; track e) { <option [value]="e">{{ e }}</option> }
            </select>
          </div>
          <div class="field">
            <label>Duration (min)</label>
            <input name="durationMinutes" type="number" [(ngModel)]="req.durationMinutes" />
          </div>
        </div>

        <div class="field">
          <label>Description</label>
          <textarea name="description" [(ngModel)]="req.description" rows="4"></textarea>
        </div>

        @if (error()) {
          <div class="form-error">{{ error() }}</div>
        }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button class="btn btn--ghost" mat-dialog-close>Cancel</button>
      <button class="btn btn--primary" (click)="submit(f)" [disabled]="saving()">
        {{ saving() ? 'Saving…' : (isEdit ? 'Save changes' : 'Log Activity') }}
      </button>
    </mat-dialog-actions>
  `,
  styles: [`
    .act-form  { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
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
export class ActivityFormDialogComponent implements OnInit {
  private svc = inject(ActivityService);
  private ref = inject(MatDialogRef<ActivityFormDialogComponent>);
  data        = inject<Activity | null>(MAT_DIALOG_DATA);

  isEdit = false;
  saving = signal(false);
  error  = signal('');

  types: ActivityType[] = [
    'CALL', 'EMAIL', 'MEETING', 'NOTE', 'TASK', 'DEMO', 'SITE_VISIT', 'LINKEDIN', 'SMS', 'OTHER'
  ];
  entityTypes: RelatedEntityType[] = ['ACCOUNT', 'CONTACT', 'LEAD', 'OPPORTUNITY'];

  req: ActivityRequest = {
    subject: '', activityType: 'CALL',
    activityDate: new Date().toISOString().slice(0, 16),
  } as ActivityRequest;

  ngOnInit(): void {
    if (this.data) {
      this.isEdit = true;
      const d = this.data;
      this.req = {
        subject:           d.subject,
        activityType:      d.activityType,
        activityDate:      d.activityDate?.slice(0, 16) ?? new Date().toISOString().slice(0, 16),
        description:       d.description ?? '',
        durationMinutes:   d.durationMinutes,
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
      ? this.svc.update(this.data!.id, this.req)
      : this.svc.create(this.req);
    op.subscribe({
      next: () => this.ref.close(true),
      error: (err: { error?: { message?: string } }) => {
        this.saving.set(false);
        this.error.set(err?.error?.message ?? 'Failed to save activity.');
      },
    });
  }
}
