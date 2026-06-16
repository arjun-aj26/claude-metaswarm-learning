import { Injectable, inject }     from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable }             from 'rxjs';
import { map }                    from 'rxjs/operators';
import { environment }            from '../../../environments/environment';
import { ApiResponse, PageRequest } from '../models/api.models';
import { Activity, ActivityRequest, Attachment, Task, TaskRequest,
         RelatedEntityType } from '../models/activity.models';

@Injectable({ providedIn: 'root' })
export class ActivityService {
  private http = inject(HttpClient);
  private base = `${environment.apiBase}/activities`;

  list(pageReq: PageRequest & { entityType?: RelatedEntityType; entityId?: string } = {}): Observable<ApiResponse<Activity[]>> {
    let params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25))
      .set('sortBy',   pageReq.sortBy  ?? 'activityDate')
      .set('sortDir',  pageReq.sortDir ?? 'DESC');
    if (pageReq.entityType) params = params.set('entityType', pageReq.entityType);
    if (pageReq.entityId)   params = params.set('entityId',   pageReq.entityId);
    return this.http.get<ApiResponse<Activity[]>>(this.base, { params });
  }

  getById(id: string): Observable<Activity> {
    return this.http.get<ApiResponse<Activity>>(`${this.base}/${id}`)
      .pipe(map(r => r.data));
  }

  create(req: ActivityRequest): Observable<Activity> {
    return this.http.post<ApiResponse<Activity>>(this.base, req)
      .pipe(map(r => r.data));
  }

  update(id: string, req: ActivityRequest): Observable<Activity> {
    return this.http.put<ApiResponse<Activity>>(`${this.base}/${id}`, req)
      .pipe(map(r => r.data));
  }

  complete(id: string): Observable<Activity> {
    return this.http.post<ApiResponse<Activity>>(`${this.base}/${id}/complete`, null)
      .pipe(map(r => r.data));
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  listAttachments(id: string): Observable<Attachment[]> {
    return this.http.get<ApiResponse<Attachment[]>>(`${this.base}/${id}/attachments`)
      .pipe(map(r => r.data));
  }

  uploadAttachment(id: string, file: File): Observable<Attachment> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<ApiResponse<Attachment>>(`${this.base}/${id}/attachments`, form)
      .pipe(map(r => r.data));
  }

  deleteAttachment(activityId: string, attachmentId: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${activityId}/attachments/${attachmentId}`);
  }

  // Tasks
  listTasks(pageReq: PageRequest = {}): Observable<ApiResponse<Task[]>> {
    const params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25))
      .set('sortBy',   pageReq.sortBy  ?? 'dueDate')
      .set('sortDir',  pageReq.sortDir ?? 'ASC');
    return this.http.get<ApiResponse<Task[]>>(`${this.base}/tasks`, { params });
  }

  createTask(req: TaskRequest): Observable<Task> {
    return this.http.post<ApiResponse<Task>>(`${this.base}/tasks`, req)
      .pipe(map(r => r.data));
  }

  updateTask(id: string, req: TaskRequest): Observable<Task> {
    return this.http.put<ApiResponse<Task>>(`${this.base}/tasks/${id}`, req)
      .pipe(map(r => r.data));
  }

  completeTask(id: string): Observable<Task> {
    return this.http.post<ApiResponse<Task>>(`${this.base}/tasks/${id}/complete`, null)
      .pipe(map(r => r.data));
  }

  deleteTask(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/tasks/${id}`);
  }
}
