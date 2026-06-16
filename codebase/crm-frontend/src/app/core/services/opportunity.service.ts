import { Injectable, inject }     from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable }             from 'rxjs';
import { map }                    from 'rxjs/operators';
import { environment }            from '../../../environments/environment';
import { ApiResponse, PageRequest } from '../models/api.models';
import { Opportunity, OpportunityRequest, Pipeline, PipelineStage } from '../models/opportunity.models';

@Injectable({ providedIn: 'root' })
export class OpportunityService {
  private http = inject(HttpClient);
  private base = `${environment.apiBase}/opportunities`;

  list(pageReq: PageRequest = {}): Observable<ApiResponse<Opportunity[]>> {
    const params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25))
      .set('sortBy',   pageReq.sortBy  ?? 'createdAt')
      .set('sortDir',  pageReq.sortDir ?? 'DESC');
    return this.http.get<ApiResponse<Opportunity[]>>(this.base, { params });
  }

  listByAccount(accountId: string, pageReq: PageRequest = {}): Observable<ApiResponse<Opportunity[]>> {
    const params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25));
    return this.http.get<ApiResponse<Opportunity[]>>(`${this.base}/by-account/${accountId}`, { params });
  }

  getById(id: string): Observable<Opportunity> {
    return this.http.get<ApiResponse<Opportunity>>(`${this.base}/${id}`)
      .pipe(map(r => r.data));
  }

  create(req: OpportunityRequest): Observable<Opportunity> {
    return this.http.post<ApiResponse<Opportunity>>(this.base, req)
      .pipe(map(r => r.data));
  }

  update(id: string, req: OpportunityRequest): Observable<Opportunity> {
    return this.http.put<ApiResponse<Opportunity>>(`${this.base}/${id}`, req)
      .pipe(map(r => r.data));
  }

  moveStage(id: string, stageId: string): Observable<Opportunity> {
    return this.http.patch<ApiResponse<Opportunity>>(`${this.base}/${id}/stage`, null, {
      params: new HttpParams().set('stageId', stageId)
    }).pipe(map(r => r.data));
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  listPipelines(): Observable<Pipeline[]> {
    return this.http.get<ApiResponse<Pipeline[]>>(`${this.base}/pipelines`)
      .pipe(map(r => r.data));
  }
}
