import { TestBed }                         from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { LeadService }                    from './lead.service';
import { ApiResponse }                    from '../models/api.models';
import { Lead, LeadRequest }              from '../models/lead.models';

const BASE = '/api/v1/leads';

function makeResponse<T>(data: T): ApiResponse<T> {
  return { status: 'success', data, meta: { requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0 } };
}

const mockLead: Lead = {
  id: 'lead-1', firstName: 'Jane', lastName: 'Doe', fullName: 'Jane Doe',
  email: 'jane@test.com', status: 'NEW', converted: false, doNotCall: false, doNotEmail: false,
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

describe('LeadService', () => {
  let svc: LeadService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule] });
    svc  = TestBed.inject(LeadService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  describe('list', () => {
    it('calls GET /leads with page params', () => {
      svc.list({ page: 1, pageSize: 20 }).subscribe();
      const req = http.expectOne(r => r.url === BASE);
      expect(req.request.method).toBe('GET');
      expect(req.request.params.get('page')).toBe('1');
      expect(req.request.params.get('pageSize')).toBe('20');
      req.flush(makeResponse([mockLead]));
    });

    it('passes status filter when provided', () => {
      svc.list({ status: 'QUALIFIED' }).subscribe();
      const req = http.expectOne(r => r.url === BASE);
      expect(req.request.params.get('status')).toBe('QUALIFIED');
      req.flush(makeResponse([]));
    });

    it('omits status param when not provided', () => {
      svc.list({}).subscribe();
      const req = http.expectOne(r => r.url === BASE);
      expect(req.request.params.has('status')).toBeFalse();
      req.flush(makeResponse([]));
    });
  });

  describe('getById', () => {
    it('calls GET /leads/:id and returns data', () => {
      let result: Lead | undefined;
      svc.getById('lead-1').subscribe(l => result = l);
      const req = http.expectOne(`${BASE}/lead-1`);
      expect(req.request.method).toBe('GET');
      req.flush(makeResponse(mockLead));
      expect(result).toEqual(mockLead);
    });
  });

  describe('create', () => {
    it('calls POST /leads and returns created lead', () => {
      const body: LeadRequest = { firstName: 'Jane', lastName: 'Doe' } as LeadRequest;
      let result: Lead | undefined;
      svc.create(body).subscribe(l => result = l);
      const req = http.expectOne(BASE);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(body);
      req.flush(makeResponse(mockLead));
      expect(result).toEqual(mockLead);
    });
  });

  describe('update', () => {
    it('calls PUT /leads/:id', () => {
      const body: LeadRequest = { firstName: 'Jane', lastName: 'Doe' } as LeadRequest;
      svc.update('lead-1', body).subscribe();
      const req = http.expectOne(`${BASE}/lead-1`);
      expect(req.request.method).toBe('PUT');
      req.flush(makeResponse(mockLead));
    });
  });

  describe('updateStatus', () => {
    it('calls PATCH /leads/:id/status', () => {
      svc.updateStatus('lead-1', 'QUALIFIED').subscribe();
      const req = http.expectOne(r => r.url === `${BASE}/lead-1/status`);
      expect(req.request.method).toBe('PATCH');
      expect(req.request.params.get('status')).toBe('QUALIFIED');
      req.flush(makeResponse(mockLead));
    });
  });

  describe('convert', () => {
    it('calls POST /leads/:id/convert', () => {
      svc.convert('lead-1', { action: 'CREATE_NEW_ACCOUNT', newAccountName: 'Acme' }).subscribe();
      const req = http.expectOne(`${BASE}/lead-1/convert`);
      expect(req.request.method).toBe('POST');
      req.flush(makeResponse(mockLead));
    });
  });

  describe('delete', () => {
    it('calls DELETE /leads/:id', () => {
      svc.delete('lead-1').subscribe();
      const req = http.expectOne(`${BASE}/lead-1`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);
    });
  });
});
