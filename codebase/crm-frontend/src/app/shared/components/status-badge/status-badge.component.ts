import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `<span class="badge badge--{{ colorClass }}">{{ label }}</span>`,
})
export class StatusBadgeComponent {
  @Input() status = '';

  private static readonly leadMap: Record<string, string> = {
    NEW: 'blue', CONTACTED: 'amber', QUALIFIED: 'green',
    UNQUALIFIED: 'red', CONVERTED: 'purple', NURTURING: 'orange',
  };

  private static readonly taskMap: Record<string, string> = {
    OPEN: 'blue', IN_PROGRESS: 'amber', WAITING: 'orange',
    COMPLETED: 'green', CANCELLED: 'red',
  };

  get label(): string { return this.status.replace(/_/g, ' '); }

  get colorClass(): string {
    return StatusBadgeComponent.leadMap[this.status]
        ?? StatusBadgeComponent.taskMap[this.status]
        ?? 'default';
  }
}
