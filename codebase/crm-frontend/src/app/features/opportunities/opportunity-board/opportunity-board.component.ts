import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CurrencyPipe, DatePipe }                     from '@angular/common';
import { FormsModule }                                from '@angular/forms';
import { MatDialog }                                  from '@angular/material/dialog';
import { OpportunityService }                         from '../../../core/services/opportunity.service';
import { RelativeTimePipe }                           from '../../../shared/pipes/relative-time.pipe';
import { ConfirmDialogComponent }                     from '../../../shared/components/confirm-dialog/confirm-dialog.component';
import { OpportunityFormDialogComponent }             from '../opportunity-form-dialog/opportunity-form-dialog.component';
import { Opportunity, Pipeline, PipelineStage }       from '../../../core/models/opportunity.models';

@Component({
  selector: 'app-opportunity-board',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, RelativeTimePipe],
  template: `
    <div class="page-header">
      <h2 class="page-title">Pipeline</h2>
      <div class="page-header-actions">
        <!-- Pipeline selector -->
        @if (pipelines().length > 1) {
          <select [(ngModel)]="selectedPipelineId" (change)="onPipelineChange()">
            @for (p of pipelines(); track p.id) {
              <option [value]="p.id">{{ p.name }}</option>
            }
          </select>
        }
        <button class="btn btn--primary" (click)="openCreate()">
          <i class="ti ti-plus"></i> New Deal
        </button>
      </div>
    </div>

    @if (loading()) {
      <div class="empty-state"><i class="ti ti-loader-2 spin"></i><p>Loading pipeline…</p></div>
    } @else {
      <!-- Pipeline value summary -->
      <div class="pipeline-summary crm-card">
        <span class="pipeline-total">
          Total: <strong>{{ totalValue() | currency:'USD':'symbol':'1.0-0' }}</strong>
        </span>
        <span class="pipeline-count">{{ allOpps().length }} opportunities</span>
      </div>

      <!-- Kanban board -->
      <div class="kanban-board">
        @for (stage of stages(); track stage.id) {
          <div class="kanban-col"
               (dragover)="onDragOver($event)"
               (drop)="onDrop($event, stage)">
            <div class="kanban-col__header">
              <span class="kanban-col__title">{{ stage.name }}</span>
              <span class="kanban-col__count">{{ byStage(stage.id).length }}</span>
              <span class="kanban-col__value">
                {{ stageValue(stage.id) | currency:'USD':'symbol':'1.0-0' }}
              </span>
            </div>

            @for (opp of byStage(stage.id); track opp.id) {
              <div class="kanban-card"
                   draggable="true"
                   (dragstart)="onDragStart($event, opp)">
                <div class="kanban-card__name">{{ opp.name }}</div>
                <div class="kanban-card__amount">{{ opp.amount | currency:'USD':'symbol':'1.0-0' }}</div>
                @if (opp.stageProbability != null) {
                  <div class="progress-bar-wrap">
                    <div class="progress-bar">
                      <div class="progress-bar__fill" [style.width.%]="opp.stageProbability"></div>
                    </div>
                    <span class="progress-bar__label">{{ opp.stageProbability }}%</span>
                  </div>
                }
                <div class="kanban-card__meta">
                  @if (opp.closeDate) {
                    <span><i class="ti ti-calendar"></i> {{ opp.closeDate | date:'MMM d' }}</span>
                  }
                  <span class="kanban-card__actions">
                    <button class="btn btn--ghost btn--icon btn--xs" title="Edit"
                            (click)="openEdit(opp); $event.stopPropagation()">
                      <i class="ti ti-pencil"></i>
                    </button>
                    <button class="btn btn--ghost btn--icon btn--xs" title="Delete"
                            (click)="deleteOpp(opp); $event.stopPropagation()">
                      <i class="ti ti-trash"></i>
                    </button>
                  </span>
                </div>
              </div>
            }

            @if (byStage(stage.id).length === 0) {
              <div class="kanban-empty">Drop here</div>
            }
          </div>
        }
      </div>
    }
  `,
  styles: [`
    .page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .page-title  { font-size: 20px; font-weight: 600; margin: 0; color: #24292f; }
    .page-header-actions { display: flex; gap: 10px; align-items: center; }
    .page-header-actions select {
      border: 1px solid var(--crm-border); border-radius: 6px; padding: 7px 10px; font-size: 14px;
    }
    .pipeline-summary {
      display: flex; gap: 20px; align-items: center; padding: 12px 20px;
      margin-bottom: 16px; font-size: 14px; color: #57606a;
    }
    .pipeline-total strong { color: #24292f; }

    .kanban-col__header {
      display: flex; align-items: center; gap: 8px;
      padding: 10px 12px 12px; border-bottom: 1px solid var(--crm-border);
    }
    .kanban-col__title { font-weight: 600; font-size: 13px; flex: 1; }
    .kanban-col__count {
      background: var(--crm-bg); border-radius: 10px; padding: 1px 7px;
      font-size: 11px; color: #57606a;
    }
    .kanban-col__value { font-size: 12px; color: #57606a; }

    .kanban-card__name   { font-weight: 600; font-size: 13px; margin-bottom: 4px; }
    .kanban-card__amount { font-size: 15px; color: var(--crm-blue); font-weight: 700; margin-bottom: 8px; }
    .kanban-card__meta   { display: flex; align-items: center; justify-content: space-between; font-size: 12px; color: #57606a; }
    .kanban-card__actions { display: flex; gap: 2px; opacity: 0; transition: opacity 0.15s; }
    .kanban-card:hover .kanban-card__actions { opacity: 1; }

    .progress-bar-wrap  { display: flex; align-items: center; gap: 6px; margin-bottom: 8px; }
    .progress-bar       { flex: 1; height: 4px; background: var(--crm-border); border-radius: 2px; overflow: hidden; }
    .progress-bar__fill { height: 100%; background: var(--crm-blue); border-radius: 2px; }
    .progress-bar__label { font-size: 11px; color: #57606a; white-space: nowrap; }

    .kanban-empty       { text-align: center; color: #c0c9d0; font-size: 12px; padding: 24px; border: 2px dashed var(--crm-border); border-radius: 6px; margin: 8px; }
    .btn--xs            { padding: 2px 4px; }

    .spin { animation: spin 0.8s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class OpportunityBoardComponent implements OnInit {
  private svc    = inject(OpportunityService);
  private dialog = inject(MatDialog);

  pipelines          = signal<Pipeline[]>([]);
  allOpps            = signal<Opportunity[]>([]);
  stages             = signal<PipelineStage[]>([]);
  loading            = signal(true);
  selectedPipelineId = '';

  private dragging: Opportunity | null = null;

  totalValue = computed(() => this.allOpps().reduce((s, o) => s + (o.amount ?? 0), 0));

  byStage(stageId: string): Opportunity[] {
    return this.allOpps().filter(o => o.stageId === stageId);
  }

  stageValue(stageId: string): number {
    return this.byStage(stageId).reduce((s, o) => s + (o.amount ?? 0), 0);
  }

  ngOnInit(): void {
    this.svc.listPipelines().subscribe(ps => {
      this.pipelines.set(ps);
      if (ps.length > 0) {
        this.selectedPipelineId = ps[0].id;
        this.stages.set(ps[0].stages ?? []);
      }
      this.loadOpps();
    });
  }

  onPipelineChange(): void {
    const p = this.pipelines().find(p => p.id === this.selectedPipelineId);
    if (p) this.stages.set(p.stages ?? []);
    this.loadOpps();
  }

  loadOpps(): void {
    this.loading.set(true);
    this.svc.list({ page: 1, pageSize: 200 }).subscribe({
      next: r => { this.allOpps.set(r.data); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  openCreate(): void {
    this.dialog.open(OpportunityFormDialogComponent, { width: '580px', data: { pipelines: this.pipelines() } })
      .afterClosed().subscribe(saved => { if (saved) this.loadOpps(); });
  }

  openEdit(opp: Opportunity): void {
    this.dialog.open(OpportunityFormDialogComponent, {
      width: '580px',
      data: { opp, pipelines: this.pipelines() },
    }).afterClosed().subscribe(saved => { if (saved) this.loadOpps(); });
  }

  deleteOpp(opp: Opportunity): void {
    this.dialog.open(ConfirmDialogComponent, {
      data: { title: 'Delete Opportunity', message: `Delete "${opp.name}"?`, confirm: 'Delete', danger: true }
    }).afterClosed().subscribe(ok => {
      if (ok) this.svc.delete(opp.id).subscribe(() => this.loadOpps());
    });
  }

  onDragStart(event: DragEvent, opp: Opportunity): void {
    this.dragging = opp;
    event.dataTransfer?.setData('text/plain', opp.id);
  }

  onDragOver(event: DragEvent): void { event.preventDefault(); }

  onDrop(event: DragEvent, stage: PipelineStage): void {
    event.preventDefault();
    if (!this.dragging || this.dragging.stageId === stage.id) return;
    const opp = this.dragging;
    this.dragging = null;
    this.svc.moveStage(opp.id, stage.id).subscribe(updated => {
      this.allOpps.update(list => list.map(o => o.id === updated.id ? updated : o));
    });
  }
}
