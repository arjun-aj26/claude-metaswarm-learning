import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule }                       from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { LeadService }   from '../../../core/services/lead.service';
import { Lead, LeadRequest, LeadRating } from '../../../core/models/lead.models';

@Component({
  selector: 'app-lead-form-dialog',
  standalone: true,
  imports: [FormsModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit Lead' : 'New Lead' }}</h2>
    <mat-dialog-content>
      <form #f="ngForm" class="lead-form">
        <div class="form-row">
          <div class="field">
            <label>First Name *</label>
            <input name="firstName" [(ngModel)]="req.firstName" required />
          </div>
          <div class="field">
            <label>Last Name *</label>
            <input name="lastName" [(ngModel)]="req.lastName" required />
          </div>
        </div>

        <div class="field">
          <label>Email</label>
          <input name="email" type="email" [(ngModel)]="req.email" />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Phone</label>
            <input name="phone" [(ngModel)]="req.phone" />
          </div>
          <div class="field">
            <label>Company</label>
            <input name="companyName" [(ngModel)]="req.companyName" />
          </div>
        </div>

        <div class="form-row">
          <div class="field">
            <label>Title</label>
            <input name="title" [(ngModel)]="req.title" />
          </div>
          <div class="field">
            <label>Rating</label>
            <select name="rating" [(ngModel)]="req.rating">
              <option value="">— None —</option>
              @for (r of ratings; track r) { <option [value]="r">{{ r }}</option> }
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
        {{ saving() ? 'Saving…' : (isEdit ? 'Save changes' : 'Create Lead') }}
      </button>
    </mat-dialog-actions>
  `,
  styles: [`
    .lead-form { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
    .form-row  { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .field     { display: flex; flex-direction: column; gap: 5px; }
    .field label { font-size: 12px; font-weight: 500; color: #57606a; }
    .field input, .field select, .field textarea {
      border: 1px solid var(--crm-border);
      border-radius: 6px;
      padding: 8px 10px;
      font-size: 14px;
      font-family: inherit;
      outline: none;
      resize: vertical;
    }
    .field input:focus, .field select:focus, .field textarea:focus {
      border-color: var(--crm-blue);
    }
    .form-error {
      background: #fef2f2;
      border: 1px solid #fecaca;
      color: #b91c1c;
      border-radius: 6px;
      padding: 10px 14px;
      font-size: 13px;
    }
  `],
})
export class LeadFormDialogComponent implements OnInit {
  private svc  = inject(LeadService);
  private ref  = inject(MatDialogRef<LeadFormDialogComponent>);
  data         = inject<Lead | null>(MAT_DIALOG_DATA);

  isEdit = false;
  saving = signal(false);
  error  = signal('');

  ratings: LeadRating[] = ['HOT', 'WARM', 'COLD'];

  req: LeadRequest = {
    firstName: '', lastName: '',
  } as LeadRequest;

  ngOnInit(): void {
    if (this.data) {
      this.isEdit = true;
      const d = this.data;
      this.req = {
        firstName:   d.firstName,
        lastName:    d.lastName,
        email:       d.email       ?? '',
        phone:       d.phone       ?? '',
        companyName: d.companyName ?? '',
        title:       d.title       ?? '',
        description: d.description ?? '',
        rating:      d.rating,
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
        this.error.set(err?.error?.message ?? 'Failed to save lead.');
      },
    });
  }
}
