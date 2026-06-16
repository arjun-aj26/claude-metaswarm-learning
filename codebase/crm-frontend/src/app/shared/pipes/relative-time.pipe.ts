import { Pipe, PipeTransform } from '@angular/core';

@Pipe({ name: 'relativeTime', standalone: true })
export class RelativeTimePipe implements PipeTransform {
  transform(value: string | Date | null | undefined): string {
    if (!value) return '';
    const now  = new Date();
    const then = new Date(value);
    const diff = Math.floor((now.getTime() - then.getTime()) / 1000);

    if (diff < 60)           return 'just now';
    if (diff < 3600)         return `${Math.floor(diff / 60)}m ago`;
    if (diff < 86400)        return `${Math.floor(diff / 3600)}h ago`;
    if (diff < 86400 * 7)   return `${Math.floor(diff / 86400)}d ago`;
    if (diff < 86400 * 30)  return `${Math.floor(diff / 86400 / 7)}w ago`;
    if (diff < 86400 * 365) return `${Math.floor(diff / 86400 / 30)}mo ago`;
    return `${Math.floor(diff / 86400 / 365)}y ago`;
  }
}
