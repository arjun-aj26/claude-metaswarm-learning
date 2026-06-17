import { TestBed }                         from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { AccountService, ContactService }  from './account.service';
import { ApiResponse }                     from '../models/api.models';
import { Account, AccountRequest, Contact } from '../models/account.models';

function makeResponse<T>(data: T): ApiResponse<T> {
  return { status: 'success', data, meta: { requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0 } };
}

const mockAccount: Account = {
  id: 'acc-1', name: 'Acme Corp',
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

const mockContact: Contact = {
  id: 'con-1', firstName: 'Alice', lastName: 'Smith', fullName: 'Alice Smith',
  doNotContact: false, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

describe('AccountService', () => {
  let svc: AccountService;
  let http: HttpTestingController;
  const BASE = '/api/v1/accounts';

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule] });
    svc  = TestBed.inject(AccountService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list() calls GET /accounts', () => {
    svc.list().subscribe();
    const req = http.expectOne(r => r.url === BASE);
    expect(req.request.method).toBe('GET');
    req.flush(makeResponse([mockAccount]));
  });

  it('getById() calls GET /accounts/:id and returns data', () => {
    let result: Account | undefined;
    svc.getById('acc-1').subscribe(a => result = a);
    const req = http.expectOne(`${BASE}/acc-1`);
    req.flush(makeResponse(mockAccount));
    expect(result).toEqual(mockAccount);
  });

  it('create() calls POST /accounts', () => {
    const body: AccountRequest = { name: 'Acme Corp' };
    svc.create(body).subscribe();
    const req = http.expectOne(BASE);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush(makeResponse(mockAccount));
  });

  it('update() calls PUT /accounts/:id', () => {
    svc.update('acc-1', { name: 'Acme 2' }).subscribe();
    const req = http.expectOne(`${BASE}/acc-1`);
    expect(req.request.method).toBe('PUT');
    req.flush(makeResponse(mockAccount));
  });

  it('delete() calls DELETE /accounts/:id', () => {
    svc.delete('acc-1').subscribe();
    const req = http.expectOne(`${BASE}/acc-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});

describe('ContactService', () => {
  let svc: ContactService;
  let http: HttpTestingController;
  const BASE = '/api/v1';

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule] });
    svc  = TestBed.inject(ContactService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('listByAccount() calls GET /accounts/:id/contacts', () => {
    svc.listByAccount('acc-1').subscribe();
    const req = http.expectOne(r => r.url === `${BASE}/accounts/acc-1/contacts`);
    expect(req.request.method).toBe('GET');
    req.flush(makeResponse([mockContact]));
  });

  it('getById() calls GET /contacts/:id and returns data', () => {
    let result: Contact | undefined;
    svc.getById('con-1').subscribe(c => result = c);
    const req = http.expectOne(`${BASE}/contacts/con-1`);
    req.flush(makeResponse(mockContact));
    expect(result).toEqual(mockContact);
  });

  it('delete() calls DELETE /contacts/:id', () => {
    svc.delete('con-1').subscribe();
    const req = http.expectOne(`${BASE}/contacts/con-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});
