import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule }                       from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { AccountService }    from '../../../core/services/account.service';
import { Account, AccountRequest } from '../../../core/models/account.models';

@Component({
  selector: 'app-account-form-dialog',
  standalone: true,
  imports: [FormsModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit Account' : 'New Account' }}</h2>
    <mat-dialog-content>
      <form #f="ngForm" class="account-form">
        <div class="field">
          <label>Account Name *</label>
          <input name="name" [(ngModel)]="req.name" required />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Industry ID</label>
            <input name="industryId" type="number" [(ngModel)]="req.industryId" />
          </div>
          <div class="field">
            <label>Employees</label>
            <input name="employeeCount" type="number" [(ngModel)]="req.employeeCount" />
          </div>
        </div>

        <div class="field">
          <label>Website</label>
          <input name="website" type="url" [(ngModel)]="req.website" />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Phone</label>
            <input name="phone" [(ngModel)]="req.phone" />
          </div>
          <div class="field">
            <label>Annual Revenue</label>
            <input name="annualRevenue" type="number" [(ngModel)]="req.annualRevenue" />
          </div>
        </div>

        @if (error()) {
          <div class="form-error">{{ error() }}</div>
        }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button class="btn btn--ghost" mat-dialog-close>Cancel</button>
      <button class="btn btn--primary" (click)="submit(f)" [disabled]="saving()">
        {{ saving() ? 'Saving…' : (isEdit ? 'Save changes' : 'Create Account') }}
      </button>
    </mat-dialog-actions>
  `,
  styles: [`
    .account-form { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
    .form-row  { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .field     { display: flex; flex-direction: column; gap: 5px; }
    .field label { font-size: 12px; font-weight: 500; color: #57606a; }
    .field input, .field textarea {
      border: 1px solid var(--crm-border); border-radius: 6px;
      padding: 8px 10px; font-size: 14px; font-family: inherit;
      outline: none; resize: vertical;
    }
    .field input:focus, .field textarea:focus { border-color: var(--crm-blue); }
    .form-error {
      background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c;
      border-radius: 6px; padding: 10px 14px; font-size: 13px;
    }
  `],
})
export class AccountFormDialogComponent implements OnInit {
  private svc = inject(AccountService);
  private ref = inject(MatDialogRef<AccountFormDialogComponent>);
  data        = inject<Account | null>(MAT_DIALOG_DATA);

  isEdit = false;
  saving = signal(false);
  error  = signal('');
  req: AccountRequest = { name: '' } as AccountRequest;

  ngOnInit(): void {
    if (this.data) {
      this.isEdit = true;
      const d = this.data;
      this.req = {
        name: d.name, industryId: d.industryId, website: d.website ?? '',
        phone: d.phone ?? '', employeeCount: d.employeeCount,
        annualRevenue: d.annualRevenue,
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
        this.error.set(err?.error?.message ?? 'Failed to save account.');
      },
    });
  }
}
