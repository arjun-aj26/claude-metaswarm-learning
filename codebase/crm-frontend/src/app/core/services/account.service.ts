import { Injectable, inject }     from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable }             from 'rxjs';
import { map }                    from 'rxjs/operators';
import { environment }            from '../../../environments/environment';
import { ApiResponse, PageRequest } from '../models/api.models';
import { Account, AccountRequest, Contact, ContactRequest } from '../models/account.models';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private http = inject(HttpClient);
  private base = `${environment.apiBase}/accounts`;

  list(pageReq: PageRequest = {}): Observable<ApiResponse<Account[]>> {
    const params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25))
      .set('sortBy',   pageReq.sortBy  ?? 'createdAt')
      .set('sortDir',  pageReq.sortDir ?? 'DESC');
    return this.http.get<ApiResponse<Account[]>>(this.base, { params });
  }

  getById(id: string): Observable<Account> {
    return this.http.get<ApiResponse<Account>>(`${this.base}/${id}`)
      .pipe(map(r => r.data));
  }

  create(req: AccountRequest): Observable<Account> {
    return this.http.post<ApiResponse<Account>>(this.base, req)
      .pipe(map(r => r.data));
  }

  update(id: string, req: AccountRequest): Observable<Account> {
    return this.http.put<ApiResponse<Account>>(`${this.base}/${id}`, req)
      .pipe(map(r => r.data));
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  transferOwner(id: string, newOwnerId: string): Observable<Account> {
    return this.http.patch<ApiResponse<Account>>(`${this.base}/${id}/owner`, null, {
      params: new HttpParams().set('newOwnerId', newOwnerId)
    }).pipe(map(r => r.data));
  }
}

@Injectable({ providedIn: 'root' })
export class ContactService {
  private http = inject(HttpClient);
  private base = `${environment.apiBase}`;

  listByAccount(accountId: string, pageReq: PageRequest = {}): Observable<ApiResponse<Contact[]>> {
    const params = new HttpParams()
      .set('page',     String(pageReq.page    ?? 1))
      .set('pageSize', String(pageReq.pageSize ?? 25));
    return this.http.get<ApiResponse<Contact[]>>(`${this.base}/accounts/${accountId}/contacts`, { params });
  }

  getById(id: string): Observable<Contact> {
    return this.http.get<ApiResponse<Contact>>(`${this.base}/contacts/${id}`)
      .pipe(map(r => r.data));
  }

  create(req: ContactRequest): Observable<Contact> {
    return this.http.post<ApiResponse<Contact>>(`${this.base}/contacts`, req)
      .pipe(map(r => r.data));
  }

  update(id: string, req: ContactRequest): Observable<Contact> {
    return this.http.put<ApiResponse<Contact>>(`${this.base}/contacts/${id}`, req)
      .pipe(map(r => r.data));
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/contacts/${id}`);
  }
}
