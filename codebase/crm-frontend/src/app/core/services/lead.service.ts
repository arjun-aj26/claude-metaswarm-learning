import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable }           from 'rxjs';
import { map }                  from 'rxjs/operators';
import { environment }          from '../../../environments/environment';
import { ApiResponse, PageRequest } from '../models/api.models';
import { Lead, LeadRequest, LeadConvertRequest, LeadStatus } from '../models/lead.models';

@Injectable({ providedIn: 'root' })
export class LeadService {
  private http = inject(HttpClient);
  private base = `${environment.apiBase}/leads`;

  list(pageReq: PageRequest & { status?: LeadStatus } = {}): Observable<ApiResponse<Lead[]>> {
    let params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25))
      .set('sortBy',   pageReq.sortBy  ?? 'createdAt')
      .set('sortDir',  pageReq.sortDir ?? 'DESC');
    if (pageReq.status) params = params.set('status', pageReq.status);
    return this.http.get<ApiResponse<Lead[]>>(this.base, { params });
  }

  getById(id: string): Observable<Lead> {
    return this.http.get<ApiResponse<Lead>>(`${this.base}/${id}`)
      .pipe(map(r => r.data));
  }

  create(req: LeadRequest): Observable<Lead> {
    return this.http.post<ApiResponse<Lead>>(this.base, req)
      .pipe(map(r => r.data));
  }

  update(id: string, req: LeadRequest): Observable<Lead> {
    return this.http.put<ApiResponse<Lead>>(`${this.base}/${id}`, req)
      .pipe(map(r => r.data));
  }

  updateStatus(id: string, status: LeadStatus): Observable<Lead> {
    return this.http.patch<ApiResponse<Lead>>(`${this.base}/${id}/status`, null, {
      params: new HttpParams().set('status', status)
    }).pipe(map(r => r.data));
  }

  convert(id: string, req: LeadConvertRequest): Observable<Lead> {
    return this.http.post<ApiResponse<Lead>>(`${this.base}/${id}/convert`, req)
      .pipe(map(r => r.data));
  }

  assignOwner(id: string, ownerUserId: string): Observable<Lead> {
    return this.http.patch<ApiResponse<Lead>>(`${this.base}/${id}/owner`, null, {
      params: new HttpParams().set('ownerUserId', ownerUserId)
    }).pipe(map(r => r.data));
  }

  triggerScoring(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/score`, null);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
