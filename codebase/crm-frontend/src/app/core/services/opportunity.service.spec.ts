import { TestBed }                         from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { OpportunityService }              from './opportunity.service';
import { ApiResponse }                     from '../models/api.models';
import { Opportunity, OpportunityRequest, Pipeline } from '../models/opportunity.models';

function makeResponse<T>(data: T): ApiResponse<T> {
  return { status: 'success', data, meta: { requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0 } };
}

const mockOpp: Opportunity = {
  id: 'opp-1', name: 'Big Deal', accountId: 'acc-1',
  pipelineId: 'pipe-1', pipelineName: 'Sales', stageId: 'stage-1', stageName: 'Proposal',
  stageProbability: 60, forecastCategory: 'BEST_CASE',
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

const mockPipeline: Pipeline = {
  id: 'pipe-1', name: 'Sales', isDefault: true, isActive: true, stages: [],
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

describe('OpportunityService', () => {
  let svc: OpportunityService;
  let http: HttpTestingController;
  const BASE = '/api/v1/opportunities';

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule] });
    svc  = TestBed.inject(OpportunityService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list() calls GET /opportunities', () => {
    svc.list().subscribe();
    const req = http.expectOne(r => r.url === BASE);
    expect(req.request.method).toBe('GET');
    req.flush(makeResponse([mockOpp]));
  });

  it('listByAccount() calls GET /opportunities/by-account/:id', () => {
    svc.listByAccount('acc-1').subscribe();
    const req = http.expectOne(r => r.url === `${BASE}/by-account/acc-1`);
    expect(req.request.method).toBe('GET');
    req.flush(makeResponse([mockOpp]));
  });

  it('getById() returns opportunity data', () => {
    let result: Opportunity | undefined;
    svc.getById('opp-1').subscribe(o => result = o);
    const req = http.expectOne(`${BASE}/opp-1`);
    req.flush(makeResponse(mockOpp));
    expect(result).toEqual(mockOpp);
  });

  it('create() calls POST /opportunities', () => {
    const body: OpportunityRequest = {
      name: 'Big Deal', accountId: 'acc-1', pipelineId: 'pipe-1', stageId: 'stage-1'
    };
    svc.create(body).subscribe();
    const req = http.expectOne(BASE);
    expect(req.request.method).toBe('POST');
    req.flush(makeResponse(mockOpp));
  });

  it('moveStage() calls PATCH /opportunities/:id/stage with stageId param', () => {
    svc.moveStage('opp-1', 'stage-2').subscribe();
    const req = http.expectOne(r => r.url === `${BASE}/opp-1/stage`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.params.get('stageId')).toBe('stage-2');
    req.flush(makeResponse(mockOpp));
  });

  it('delete() calls DELETE /opportunities/:id', () => {
    svc.delete('opp-1').subscribe();
    const req = http.expectOne(`${BASE}/opp-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('listPipelines() calls GET /opportunities/pipelines and returns data', () => {
    let result: Pipeline[] | undefined;
    svc.listPipelines().subscribe(p => result = p);
    const req = http.expectOne(`${BASE}/pipelines`);
    expect(req.request.method).toBe('GET');
    req.flush(makeResponse([mockPipeline]));
    expect(result).toEqual([mockPipeline]);
  });
});
