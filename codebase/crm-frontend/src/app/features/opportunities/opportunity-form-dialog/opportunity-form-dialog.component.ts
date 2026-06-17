import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule }                       from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { OpportunityService }        from '../../../core/services/opportunity.service';
import { Opportunity, OpportunityRequest, Pipeline, ForecastCategory } from '../../../core/models/opportunity.models';

interface DialogData {
  opp?:       Opportunity;
  pipelines:  Pipeline[];
}

@Component({
  selector: 'app-opportunity-form-dialog',
  standalone: true,
  imports: [FormsModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit Opportunity' : 'New Opportunity' }}</h2>
    <mat-dialog-content>
      <form #f="ngForm" class="opp-form">
        <div class="field">
          <label>Name *</label>
          <input name="name" [(ngModel)]="req.name" required />
        </div>

        <div class="field">
          <label>Amount</label>
          <input name="amount" type="number" [(ngModel)]="req.amount" />
        </div>

        <div class="form-row">
          <div class="field">
            <label>Pipeline</label>
            <select name="pipelineId" [(ngModel)]="req.pipelineId" (change)="onPipelineChange()">
              @for (p of data.pipelines; track p.id) {
                <option [value]="p.id">{{ p.name }}</option>
              }
            </select>
          </div>
          <div class="field">
            <label>Stage</label>
            <select name="stageId" [(ngModel)]="req.stageId">
              @for (s of currentStages; track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </div>
        </div>

        <div class="form-row">
          <div class="field">
            <label>Close Date</label>
            <input name="closeDate" type="date" [(ngModel)]="req.closeDate" />
          </div>
          <div class="field">
            <label>Forecast Category</label>
            <select name="forecastCategory" [(ngModel)]="req.forecastCategory">
              @for (fc of forecastCategories; track fc) {
                <option [value]="fc">{{ fc.replaceAll('_', ' ') }}</option>
              }
            </select>
          </div>
        </div>

        <div class="field">
          <label>Account ID</label>
          <input name="accountId" [(ngModel)]="req.accountId"
                 placeholder="Paste account UUID (required)" />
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
        {{ saving() ? 'Saving…' : (isEdit ? 'Save changes' : 'Create') }}
      </button>
    </mat-dialog-actions>
  `,
  styles: [`
    .opp-form  { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
    .form-row  { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .field     { display: flex; flex-direction: column; gap: 5px; }
    .field label { font-size: 12px; font-weight: 500; color: #57606a; }
    .field input, .field select, .field textarea {
      border: 1px solid var(--crm-border); border-radius: 6px;
      padding: 8px 10px; font-size: 14px; font-family: inherit;
      outline: none; resize: vertical;
    }
    .field input:focus, .field select:focus, .field textarea:focus { border-color: var(--crm-blue); }
    .form-error {
      background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c;
      border-radius: 6px; padding: 10px 14px; font-size: 13px;
    }
  `],
})
export class OpportunityFormDialogComponent implements OnInit {
  private svc = inject(OpportunityService);
  private ref = inject(MatDialogRef<OpportunityFormDialogComponent>);
  data        = inject<DialogData>(MAT_DIALOG_DATA);

  isEdit = false;
  saving = signal(false);
  error  = signal('');

  forecastCategories: ForecastCategory[] = [
    'PIPELINE', 'BEST_CASE', 'COMMIT', 'CLOSED_WON', 'CLOSED_LOST', 'OMITTED'
  ];

  req: OpportunityRequest = {
    name: '', accountId: '', pipelineId: '', stageId: '',
    amount: 0, forecastCategory: 'PIPELINE',
  };

  get currentStages() {
    return this.data.pipelines.find(p => p.id === this.req.pipelineId)?.stages ?? [];
  }

  ngOnInit(): void {
    if (this.data.opp) {
      this.isEdit = true;
      const o = this.data.opp;
      this.req = {
        name: o.name, accountId: o.accountId, pipelineId: o.pipelineId ?? '', stageId: o.stageId ?? '',
        amount: o.amount ?? 0, forecastCategory: o.forecastCategory ?? 'PIPELINE',
        description: o.description ?? '', closeDate: o.closeDate ?? '',
      };
    } else if (this.data.pipelines.length > 0) {
      this.req.pipelineId = this.data.pipelines[0].id;
      const first = this.data.pipelines[0].stages?.[0];
      if (first) this.req.stageId = first.id;
    }
  }

  onPipelineChange(): void {
    const first = this.currentStages[0];
    if (first) this.req.stageId = first.id;
  }

  submit(f: { valid: boolean }): void {
    if (!f.valid) return;
    this.saving.set(true);
    this.error.set('');
    const op = this.isEdit
      ? this.svc.update(this.data.opp!.id, this.req)
      : this.svc.create(this.req);
    op.subscribe({
      next: () => this.ref.close(true),
      error: (err: { error?: { message?: string } }) => {
        this.saving.set(false);
        this.error.set(err?.error?.message ?? 'Failed to save opportunity.');
      },
    });
  }
}
